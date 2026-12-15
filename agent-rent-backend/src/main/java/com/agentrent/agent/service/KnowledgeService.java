package com.agentrent.agent.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.entity.AgentKnowledgeChunk;
import com.agentrent.agent.entity.AgentKnowledgeDoc;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.mapper.AgentKnowledgeChunkMapper;
import com.agentrent.agent.mapper.AgentKnowledgeDocMapper;
import com.agentrent.agent.rag.EmbeddingCodec;
import com.agentrent.agent.rag.HybridKnowledgeRetriever;
import com.agentrent.agent.rag.TextChunker;
import com.agentrent.common.BusinessException;
import com.agentrent.runtime.service.LlmGatewayClient;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 智能体知识库文档异步解析、切片与向量化入库服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeService {

    private final AgentInfoMapper agentInfoMapper;
    private final AgentKnowledgeDocMapper docMapper;
    private final AgentKnowledgeChunkMapper chunkMapper;
    private final LlmGatewayClient llmGatewayClient;
    private final HybridKnowledgeRetriever hybridKnowledgeRetriever;

    private final ExecutorService indexExecutor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "kb-indexer");
        thread.setDaemon(true);
        return thread;
    });

    @PreDestroy
    public void shutdown() {
        indexExecutor.shutdownNow();
    }

    public AgentKnowledgeDoc uploadDocument(Long agentId, Long sellerId, MultipartFile file) {
        AgentInfo agent = requireOwnedAgent(agentId, sellerId);
        if (file == null || file.isEmpty()) {
            throw new BusinessException("上传文件不能为空");
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "knowledge.txt";
        String ext = extractExt(fileName);
        String text = extractText(file, ext);
        if (text.isBlank()) {
            throw new BusinessException("未能从文件中提取到有效文本内容");
        }

        AgentKnowledgeDoc doc = new AgentKnowledgeDoc();
        doc.setAgentId(agent.getId());
        doc.setFileName(fileName);
        doc.setFileType(ext.toUpperCase(Locale.ROOT));
        doc.setCharCount(text.length());
        doc.setChunkCount(0);
        doc.setStatus("PROCESSING");
        docMapper.insert(doc);

        indexExecutor.submit(() -> indexDocumentAsync(agent.getId(), doc.getId(), text));
        return doc;
    }

    private void indexDocumentAsync(Long agentId, Long docId, String text) {
        try {
            List<String> slices = TextChunker.split(text);
            for (int i = 0; i < slices.size(); i++) {
                String slice = slices.get(i);
                float[] vector = llmGatewayClient.createEmbedding(slice);
                AgentKnowledgeChunk chunk = new AgentKnowledgeChunk();
                chunk.setAgentId(agentId);
                chunk.setDocId(docId);
                chunk.setChunkIndex(i + 1);
                chunk.setContent(slice);
                if (vector != null) {
                    chunk.setEmbeddingBlob(EmbeddingCodec.encode(vector));
                    chunk.setEmbeddingDim(vector.length);
                } else {
                    chunk.setEmbeddingDim(0);
                }
                chunkMapper.insert(chunk);
            }

            AgentKnowledgeDoc readyDoc = new AgentKnowledgeDoc();
            readyDoc.setId(docId);
            readyDoc.setChunkCount(slices.size());
            readyDoc.setStatus("READY");
            docMapper.updateById(readyDoc);
            hybridKnowledgeRetriever.evictCache(agentId);
        } catch (Exception ex) {
            log.error("Async knowledge indexing failed for docId={}", docId, ex);
            AgentKnowledgeDoc failedDoc = new AgentKnowledgeDoc();
            failedDoc.setId(docId);
            failedDoc.setStatus("FAILED");
            docMapper.updateById(failedDoc);
        }
    }

    public List<AgentKnowledgeDoc> listDocuments(Long agentId, Long sellerId) {
        requireOwnedAgent(agentId, sellerId);
        return docMapper.selectList(
                new LambdaQueryWrapper<AgentKnowledgeDoc>()
                        .eq(AgentKnowledgeDoc::getAgentId, agentId)
                        .orderByDesc(AgentKnowledgeDoc::getId));
    }

    public List<AgentKnowledgeChunk> listChunks(Long docId, Long sellerId) {
        AgentKnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            throw new BusinessException(404, "知识文档不存在");
        }
        requireOwnedAgent(doc.getAgentId(), sellerId);
        return chunkMapper.selectList(
                new LambdaQueryWrapper<AgentKnowledgeChunk>()
                        .eq(AgentKnowledgeChunk::getDocId, docId)
                        .orderByAsc(AgentKnowledgeChunk::getChunkIndex));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDocument(Long docId, Long sellerId) {
        AgentKnowledgeDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            throw new BusinessException(404, "知识文档不存在");
        }
        requireOwnedAgent(doc.getAgentId(), sellerId);
        chunkMapper.delete(new LambdaQueryWrapper<AgentKnowledgeChunk>().eq(AgentKnowledgeChunk::getDocId, docId));
        docMapper.deleteById(docId);
        hybridKnowledgeRetriever.evictCache(doc.getAgentId());
    }

    private AgentInfo requireOwnedAgent(Long agentId, Long sellerId) {
        AgentInfo agent = agentInfoMapper.selectById(agentId);
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        if (!agent.getSellerId().equals(sellerId) && !agent.getOwnerUserId().equals(sellerId)) {
            throw new BusinessException(403, "无权操作该智能体的知识库");
        }
        return agent;
    }

    private String extractExt(String fileName) {
        int idx = fileName.lastIndexOf('.');
        if (idx < 0 || idx == fileName.length() - 1) {
            return "txt";
        }
        return fileName.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private String extractText(MultipartFile file, String ext) {
        try {
            if ("pdf".equals(ext)) {
                try (PDDocument pdf = PDDocument.load(file.getInputStream())) {
                    return new PDFTextStripper().getText(pdf);
                }
            }
            if ("txt".equals(ext) || "md".equals(ext) || "markdown".equals(ext)) {
                return new String(file.getBytes(), StandardCharsets.UTF_8);
            }
            throw new BusinessException("仅支持 TXT、Markdown(.md)、PDF 格式文件");
        } catch (BusinessException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BusinessException("文档解析失败：" + ex.getMessage());
        }
    }
}

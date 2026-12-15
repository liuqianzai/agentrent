package com.agentrent.agent.mapper;

import com.agentrent.agent.entity.AgentKnowledgeChunk;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 知识库切片 Mapper
 */
@Mapper
public interface AgentKnowledgeChunkMapper extends BaseMapper<AgentKnowledgeChunk> {

    @Select("SELECT id, agent_id, doc_id, chunk_index, content, embedding_blob, embedding_dim, created_at " +
            "FROM agent_knowledge_chunk " +
            "WHERE agent_id = #{agentId} AND MATCH(content) AGAINST(#{query} IN NATURAL LANGUAGE MODE) " +
            "LIMIT #{limit}")
    List<AgentKnowledgeChunk> searchByFullText(@Param("agentId") Long agentId,
                                               @Param("query") String query,
                                               @Param("limit") int limit);
}

package com.agentrent.custom.mapper;

import com.agentrent.custom.entity.CustomOrderMessage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定制沟通留言 Mapper
 */
@Mapper
public interface CustomOrderMessageMapper extends BaseMapper<CustomOrderMessage> {
}

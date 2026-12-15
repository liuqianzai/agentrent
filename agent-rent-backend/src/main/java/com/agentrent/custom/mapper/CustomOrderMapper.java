package com.agentrent.custom.mapper;

import com.agentrent.custom.entity.CustomOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定制担保订单 Mapper
 */
@Mapper
public interface CustomOrderMapper extends BaseMapper<CustomOrder> {
}

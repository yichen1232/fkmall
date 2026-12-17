package com.fangkuai.fk.member.dao;

import com.fangkuai.fk.member.entity.MemberEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会员
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:09:23
 */
@Mapper
public interface MemberDao extends BaseMapper<MemberEntity> {
	
}

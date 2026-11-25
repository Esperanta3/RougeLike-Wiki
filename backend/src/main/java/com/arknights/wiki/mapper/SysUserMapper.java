package com.arknights.wiki.mapper;

import com.arknights.wiki.entity.SysUser;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户表 Mapper。继承 BaseMapper 即获得单表 CRUD，无需手写 SQL。
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}

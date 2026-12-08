package com.example.demo.service;


import com.example.demo.dto.UserCreateRequest;
import com.example.demo.dto.UserUpdateRequest;
import com.example.demo.entity.User;
import com.example.demo.exception.BusinessException;
import com.example.demo.interceptor.LoginInterceptor;
import com.example.demo.mapper.UserMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import java.util.List;
/**
 * @Service 表示这是业务逻辑层组件。
 *
 * Service 负责处理业务规则。
 * 比如：
 * - 参数是否合法
 * - 用户是否存在
 * - 是否允许创建
 * - 调用 Repository 查数据
 */
@Service
public class UserService {
    private final UserMapper userMapper;
    private final RedisService redisService;
    private LoginInterceptor loginInterceptor;

    /**
     * 构造方法注入 UserMapper。
     *
     * Spring 会自动创建 UserMapper 的代理对象并传进来。
     */
    public UserService(UserMapper userMapper) {
        this(userMapper, (RedisService) null);
    }

    @Autowired
    public UserService(UserMapper userMapper, ObjectProvider<RedisService> redisServiceProvider) {
        this(userMapper, redisServiceProvider == null ? null : redisServiceProvider.getIfAvailable());
    }

    public UserService(UserMapper userMapper, RedisService redisService) {
        this.userMapper = userMapper;
        this.redisService = redisService;
    }

    @Autowired(required = false)
    public void setLoginInterceptor(LoginInterceptor loginInterceptor) {
        this.loginInterceptor = loginInterceptor;
    }

    public User getUserById(Long id) {

        if (id == null || id <= 0) {
            throw new BusinessException("用户 id 不合法");
        }

        User user = userMapper.selectById(id);

        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        return user;
    }
    public User createUser(UserCreateRequest request) {

        User user = new User();
        user.setName(request.getName());
        user.setRole(request.getRole());
        user.setEmail(request.getEmail());
        userMapper.insert(user);
        return user;
    }
    public List<User> getAllUsers() {

        return userMapper.selectList(null);
    }
    public void deleteUserById(Long id) {

        if (id == null || id <= 0) {
            throw new BusinessException("用户 id 不合法");
        }

        User user = userMapper.selectById(id);

        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        userMapper.deleteById(id);
    }
    public User updateUser(Long id, UserUpdateRequest request) {

        if (id == null || id <= 0) {
            throw new BusinessException("用户 id 不合法");
        }

        User oldUser = userMapper.selectById(id);

        if (oldUser == null) {
            throw new BusinessException("用户不存在");
        }
        oldUser.setName(request.getName());
        oldUser.setRole(request.getRole());
        oldUser.setEmail(request.getEmail());

        userMapper.updateById(oldUser);

        return oldUser;
    }

    public User updateUserRole(Long id, String role) {
        if (id == null || id <= 0) {
            throw new BusinessException("用户 id 不合法");
        }
        if (role == null || role.isBlank()) {
            throw new BusinessException("角色不能为空");
        }
        String normalizedRole = role.trim().toUpperCase();
        if (!List.of("ADMIN", "OPS", "USER").contains(normalizedRole)) {
            throw new BusinessException("不支持的角色：" + role + "（仅允许 ADMIN / OPS / USER）");
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setRole(normalizedRole);
        userMapper.updateById(user);
        if (redisService != null) {
            try {
                redisService.set("user:role:" + id, normalizedRole, 7200);
            } catch (Exception ignored) {
            }
        }
        if (loginInterceptor != null) {
            loginInterceptor.evictUser(id);
        }
        return user;
    }


    public Page<User> pageUsers(Long pageNum, Long pageSize) {

        if (pageNum == null || pageNum <= 0) {
            pageNum = 1L;
        }

        if (pageSize == null || pageSize <= 0) {
            pageSize = 10L;
        }

        if (pageSize > 100) {
            throw new BusinessException("每页最多只能查询 100 条");
        }

        Page<User> page = new Page<>(pageNum, pageSize);

        return userMapper.selectPage(page, null);
    }
    public List<User> searchUsers(String name, String role) {

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();

        /**
         * 如果 name 不为空，就按 name 模糊查询。
         */
        if (name != null && !name.isBlank()) {
            wrapper.like(User::getName, name);
        }

        /**
         * 如果 role 不为空，就按 role 精确查询。
         */
        if (role != null && !role.isBlank()) {
            wrapper.eq(User::getRole, role);
        }

        return userMapper.selectList(wrapper);
    }
}

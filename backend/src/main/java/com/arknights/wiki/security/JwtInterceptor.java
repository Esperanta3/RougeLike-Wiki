package com.arknights.wiki.security;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 鉴权拦截器。
 *
 * <p>规则：</p>
 * <ul>
 *   <li>{@link PublicApi} 标注的接口允许匿名访问，带了合法 token 也会解析出身份（用于“已收藏”标记）；</li>
 *   <li>其余接口必须携带合法 token，否则 401；</li>
 *   <li>{@link AdminOnly} 标注的接口还要求 ADMIN 角色，否则 403。</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 跨域预检请求直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        LoginUser user = authenticate(request);
        boolean publicApi = handlerMethod.hasMethodAnnotation(PublicApi.class);

        if (user == null) {
            if (publicApi) {
                return true;
            }
            throw new BizException(ResultCode.UNAUTHORIZED);
        }

        UserContext.set(user);

        if (handlerMethod.hasMethodAnnotation(AdminOnly.class) && !user.isAdmin()) {
            throw new BizException(ResultCode.FORBIDDEN, "该操作仅限管理员");
        }
        return true;
    }

    /**
     * 解析 token；任何异常都视为未登录（公开接口场景下不应报错）。
     */
    private LoginUser authenticate(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        String token = jwtUtil.resolveToken(header);
        if (!StringUtils.hasText(token)) {
            return null;
        }
        try {
            return jwtUtil.parse(token);
        } catch (Exception e) {
            log.debug("token 解析失败: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 线程复用前必须清理，否则下一个请求会读到上一个用户的身份
        UserContext.clear();
    }
}

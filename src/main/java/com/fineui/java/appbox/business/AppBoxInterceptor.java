package com.fineui.java.appbox.business;

import com.fineui.java.autoconfigure.StateCodec;
import com.fineui.java.core.ClientCommand;
import com.fineui.java.core.MessageBoxIcon;
import com.fineui.java.core.PageContext;
import com.fineui.java.core.PageRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 页面请求拦截器（首屏 GET 与回发 POST 都经过）：
 * <ol>
 *   <li>已登录用户手工访问登录页 → 直接跳首页；</li>
 *   <li>已登录用户的每次请求 → 刷新在线记录（按节流间隔写库）；</li>
 *   <li>页面类上有 {@link CheckPower} 时校验页面权限。首次访问跳转到独立的 403 页面，
 *       FineUI 回发在原页显示警告弹框，其他请求直接返回 403。</li>
 * </ol>
 * 页面检查通过后，具体操作仍由 FineUI 在调用事件前检查。
 */
@Component
public class AppBoxInterceptor implements HandlerInterceptor {

    public static final String CHECK_POWER_FAIL_PAGE_MESSAGE = "您已无权访问此页面，请联系管理员。";
    public static final String CHECK_POWER_FAIL_ACTION_MESSAGE = "您无权进行此操作！";

    private final PageRegistry registry;
    private final AuthService authService;
    private final OnlineService onlineService;
    private final StateCodec codec;
    private final String homeRoute;

    public AppBoxInterceptor(PageRegistry registry, AuthService authService, OnlineService onlineService,
                             StateCodec codec, @Value("${fineui.home:index}") String homeRoute) {
        this.registry = registry;
        this.authService = authService;
        this.onlineService = onlineService;
        this.codec = codec;
        this.homeRoute = homeRoute;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String canonical = registry.canonicalRoute(RouteUtil.routeOf(request, homeRoute));
        AppBoxUser user = AuthService.currentUser();
        boolean isGet = "GET".equalsIgnoreCase(request.getMethod());

        if ("login".equals(canonical) && user != null && isGet) {
            response.sendRedirect(request.getContextPath() + "/");
            return false;
        }
        if (user != null) {
            // 用户被禁用或删除后，其已登录的会话应立即失效（会话身份是登录那一刻的快照）
            if (!authService.isActiveUser(user)) {
                authService.logout();
                if (isGet) {
                    response.sendRedirect(request.getContextPath() + "/login");
                } else {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.setContentType("text/plain;charset=UTF-8");
                    response.getWriter().write("账号已被禁用或删除，请重新登录！");
                }
                return false;
            }
            onlineService.update(user.getId(), request.getSession(true));
        }
        if (canonical != null) {
            Class<?> pageClass = registry.pageClass(canonical);
            CheckPower checkPower = pageClass == null ? null : pageClass.getAnnotation(CheckPower.class);
            if (checkPower != null && !authService.checkPower(checkPower.value())) {
                if (isGet) {
                    response.sendRedirect(request.getContextPath() + "/access-denied");
                } else if ("POST".equalsIgnoreCase(request.getMethod())
                        && "true".equals(request.getHeader("X-FineUI-Ajax"))) {
                    writePageDeniedNotification(response);
                } else {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                }
                return false;
            }
        }
        return true;
    }

    private void writePageDeniedNotification(HttpServletResponse response) throws IOException {
        // 拦截器先于 FineUI 回发控制器执行。这里只登记警告弹框，不创建业务页面，也不加载控件数据。
        PageContext.begin(null, true);
        try {
            PageContext.execute(ClientCommand.alert(CHECK_POWER_FAIL_PAGE_MESSAGE, MessageBoxIcon.Warning));
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(codec.write(Map.of("commands", PageContext.current().commands())));
        } finally {
            // 即使输出失败，也不能把本次命令留给复用当前线程的下一个请求。
            PageContext.clear();
        }
    }
}

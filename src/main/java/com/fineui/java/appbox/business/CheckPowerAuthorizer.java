package com.fineui.java.appbox.business;

import com.fineui.java.core.ClientCommand;
import com.fineui.java.core.MessageBoxIcon;
import com.fineui.java.web.EventAuthorizationFailedContext;
import com.fineui.java.web.FineUIEventAuthorizer;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

/** 按当前登录账号检查操作权限，复用原有权限版本与缓存失效机制。 */
@Component
public final class CheckPowerAuthorizer
        implements FineUIEventAuthorizer<CheckPower> {

    private static final Logger LOG = LoggerFactory.getLogger(CheckPowerAuthorizer.class);
    private final AuthService authService;

    public CheckPowerAuthorizer(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public Future<Boolean> authorize(CheckPower rule, HttpServletRequest request) {
        String name = rule.value();
        if (name.isBlank()) {
            throw new IllegalStateException("操作权限名不能为空。");
        }

        boolean allowed = authService.isAuthenticated() && authService.checkPower(name);
        return CompletableFuture.completedFuture(allowed);
    }

    @Override
    public Future<ClientCommand> onAuthorizationFailed(CheckPower rule, EventAuthorizationFailedContext context) {
        // 日志区分单条和批量删除等事件入口，通知只显示用户能看懂的权限标题。
        LOG.warn("拒绝操作，权限 {}，事件 {}.{}", rule.value(),
                context.getPageType().getSimpleName(), context.getHandlerMethod().getName());

        String message = authService.getPowerDeniedMessage(rule.value());
        return CompletableFuture.completedFuture(ClientCommand.notify(message, MessageBoxIcon.Warning));
    }
}

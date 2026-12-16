package com.fineui.java.appbox.business;

import com.fineui.java.web.FineUIEventAuthorizer;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

/** 按当前登录账号检查操作权限，复用原有权限版本与缓存失效机制。 */
@Component
public final class CheckPowerAuthorizer
        implements FineUIEventAuthorizer<CheckPower> {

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
}

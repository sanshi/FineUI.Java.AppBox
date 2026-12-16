package com.fineui.java.appbox.business;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.fineui.java.web.FineUIEventAuthorize;

/** 类上的权限由页面拦截器检查，事件上的权限由 FineUI 在调用操作前检查。 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@FineUIEventAuthorize(CheckPowerAuthorizer.class)
public @interface CheckPower {

    String value();
}

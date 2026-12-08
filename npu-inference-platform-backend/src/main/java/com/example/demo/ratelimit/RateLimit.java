package com.example.demo.ratelimit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation enabling Redis + Lua atomic sliding-window rate limiting on controller endpoints.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    String prefix();

    int maxCount() default 20;

    long windowSeconds() default 60;

    String message() default "请求过于频繁，请稍后再试";
}

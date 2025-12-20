package com.finsync.bankingsystem.gateway.core.util;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.spi.LoggingEventBuilder;
import org.slf4j.event.Level;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Loggable {
    Level level() default Level.INFO;

    boolean includePerformanceMetrics() default false;

    String[] maskedParams() default {};

}

@Slf4j
@Aspect
@Component
class LoggerAspect {

    private Object[] maskSensitiveData(ProceedingJoinPoint joinPoint, Object[] args, String[] maskedParams) {
        if (maskedParams == null || maskedParams.length == 0) {
            return args;
        }
        org.aspectj.lang.reflect.MethodSignature signature = (org.aspectj.lang.reflect.MethodSignature) joinPoint
                .getSignature();
        String[] paramNames = signature.getParameterNames();

        if (paramNames == null || paramNames.length != args.length) {
            return args;
        }

        Object[] maskedArgs = new Object[args.length];
        System.arraycopy(args, 0, maskedArgs, 0, args.length);

        for (int i = 0; i < paramNames.length; i++) {
            for (String maskedParam : maskedParams) {
                if (paramNames[i].equalsIgnoreCase(maskedParam)) {
                    maskedArgs[i] = "*****";
                    break;
                }
            }
        }
        return maskedArgs;
    }

    @Around("@annotation(loggable)")
    public Object logMethodExecution(ProceedingJoinPoint joinPoint, Loggable loggable) throws Throwable {
        String methodName = joinPoint.getSignature().getName();
        Object[] args = joinPoint.getArgs();

        if (loggable.maskedParams().length > 0) {
            args = maskSensitiveData(joinPoint, args, loggable.maskedParams());
        }
        log.atLevel(loggable.level())
                .addKeyValue("method", methodName)
                .addKeyValue("args", java.util.Arrays.deepToString(args))
                .log("Entering method");
        try {
            long startTime = System.nanoTime();
            Object tempObject = joinPoint.proceed();

            LoggingEventBuilder exitLog = log.atLevel(loggable.level())
                    .addKeyValue("method", methodName)
                    .addKeyValue("args", java.util.Arrays.deepToString(args));

            if (loggable.includePerformanceMetrics()) {
                long endTime = System.nanoTime();
                exitLog.addKeyValue("duration", (endTime - startTime) / 1_000_000);
            }

            exitLog.log("Exiting method");
            return tempObject;

        } catch (Exception e) {
            log.atError()
                    .addKeyValue("method", methodName)
                    .addKeyValue("args", args)
                    .addKeyValue("exception", e.getMessage())
                    .log("Exception in method");
            throw e;
        }
    }

}
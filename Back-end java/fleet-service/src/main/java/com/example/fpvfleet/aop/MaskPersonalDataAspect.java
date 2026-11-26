package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.Collection;

@Aspect
@Component
@RequiredArgsConstructor
public class MaskPersonalDataAspect {

    private final AuthenticatedUser authenticatedUser;

    @Around("@annotation(maskPersonalData)")
    public Object mask(ProceedingJoinPoint joinPoint, MaskPersonalData maskPersonalData) throws Throwable {
        Object result = joinPoint.proceed();
        if (authenticatedUser.hasRole(maskPersonalData.unlessRole())) {
            return result;
        }
        return maskValue(result);
    }

    private Object maskValue(Object value) {
        if (value instanceof Maskable<?> maskable) {
            return maskable.masked();
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream().map(this::maskValue).toList();
        }
        return value;
    }
}

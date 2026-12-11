package com.eitms.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfTokensTest {
    @Test
    void validatesSubmittedTokenAndRejectsMissingOrIncorrectTokens() {
        HttpSession session = proxy(HttpSession.class, (method, args) ->
                "getAttribute".equals(method) && CsrfTokens.SESSION_ATTRIBUTE.equals(args[0])
                        ? "expected-token" : null);

        HttpServletRequest validRequest = proxy(HttpServletRequest.class, (method, args) -> {
            if ("getParameter".equals(method) && "_csrf".equals(args[0])) {
                return "expected-token";
            }
            return null;
        });
        HttpServletRequest invalidRequest = proxy(HttpServletRequest.class, (method, args) -> {
            if ("getParameter".equals(method) && "_csrf".equals(args[0])) {
                return "wrong-token";
            }
            return null;
        });
        HttpServletRequest missingRequest = proxy(HttpServletRequest.class,
                (method, args) -> null);

        assertTrue(CsrfTokens.isValid(validRequest, session));
        assertFalse(CsrfTokens.isValid(invalidRequest, session));
        assertFalse(CsrfTokens.isValid(missingRequest, session));
        assertFalse(CsrfTokens.isValid(validRequest, null));
    }

    private static <T> T proxy(Class<T> type, Invocation invocation) {
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (instance, method, args) -> invocation.invoke(method.getName(), args));
        return type.cast(proxy);
    }

    @FunctionalInterface
    private interface Invocation {
        Object invoke(String method, Object[] args);
    }
}

package com.example.leavescheduler.web;

import com.example.leavescheduler.service.LeaveException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.io.IOException;
import java.net.URI;

@ControllerAdvice
public class GlobalModelAdvice {

    /**
     * A business-rule error from a button (approve, withdraw...): go back to the page
     * the user came from and show the message there.
     */
    @ExceptionHandler(LeaveException.class)
    public void handleLeaveException(LeaveException e, HttpServletRequest req, HttpServletResponse res)
            throws IOException {
        RequestContextUtils.getOutputFlashMap(req).put("error", e.getMessage());
        res.sendRedirect(safeBackUrl(req));
    }

    /** Only redirect to a path on this site, never to another host named in the Referer. */
    private static String safeBackUrl(HttpServletRequest req) {
        String referer = req.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                if (uri.getHost() == null || uri.getHost().equalsIgnoreCase(req.getServerName())) {
                    String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
                    if (path.startsWith("/") && !path.startsWith("//")) {
                        return path + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                    }
                }
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return req.getContextPath() + "/";
    }
}

package com.company.autoplatform.config;

import com.company.autoplatform.workspace.WorkspaceAccessSupport;
import com.company.autoplatform.workspace.WorkspacePermissionCatalog;
import com.company.autoplatform.workspace.WorkspaceScope;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class WorkspacePermissionAccessInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private final WorkspaceAccessSupport workspaceAccessSupport;

    public WorkspacePermissionAccessInterceptor(WorkspaceAccessSupport workspaceAccessSupport) {
        this.workspaceAccessSupport = workspaceAccessSupport;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        if (uri.startsWith("/api/automation/web/ci/batches/run")) {
            return true;
        }

        String normalizedUri = WorkspacePermissionRuleResolver.normalizeUri(uri);
        String module = WorkspacePermissionRuleResolver.resolveModule(normalizedUri);
        String permissionCode = WorkspacePermissionRuleResolver.resolvePermissionCode(request.getMethod(), normalizedUri);
        if (!WorkspacePermissionCatalog.contains(permissionCode)) {
            return true;
        }

        String workspaceCode = WorkspaceScope.normalize(request.getHeader(WorkspaceScope.HEADER));
        if (WorkspaceScope.isAll(workspaceCode)) {
            if ("tasks".equals(module) && isReadOnlyMethod(request.getMethod())) {
                workspaceAccessSupport.listReadableWorkspaceCodes()
                        .forEach(code -> workspaceAccessSupport.requirePermission(code, permissionCode));
            } else {
                workspaceAccessSupport.requirePlatformAdmin();
            }
        } else {
            workspaceAccessSupport.requirePermission(workspaceCode, permissionCode);
        }
        return true;
    }

    private boolean isReadOnlyMethod(String method) {
        return HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this)
                .addPathPatterns(
                        "/api/cases/**",
                        "/api/test-management/**",
                        "/api/automation/api/**",
                        "/api/automation/web/**",
                        "/api/bugs/**",
                        "/api/tasks/**",
                        "/api/reports/**",
                        "/api/report-shares/**",
                        "/api/settings/**"
                )
                .order(20);
    }
}

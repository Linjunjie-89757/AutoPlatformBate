package com.company.autoplatform.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class WorkspacePermissionRuleResolverTests {

    @ParameterizedTest
    @CsvSource({
            // cases (default module)
            "GET, /api/cases, cases.view",
            "POST, /api/cases, cases.create",
            "PUT, /api/cases/1, cases.edit",
            "DELETE, /api/cases/1, cases.delete",
            "GET, /api/cases/export, cases.export",
            "POST, /api/cases/batch/delete, cases.delete",
            "POST, /api/cases/batch/move, cases.edit",
            "POST, /api/cases/1/attachments, cases.edit",
            "DELETE, /api/cases/1/attachments/2, cases.edit",
            "POST, /api/cases/1/comments, cases.edit",
            "DELETE, /api/cases/1/comments/2, cases.edit",
            "POST, /api/cases/1/run, cases.execute",
            // bugs nested under cases/reports
            "GET, /api/cases/1/bugs, bugs.view",
            "POST, /api/reports/1/bugs, bugs.create",
            "GET, /api/bugs, bugs.view",
            "POST, /api/bugs/1/assign, bugs.review",
            "POST, /api/bugs/1/transition, bugs.review",
            "DELETE, /api/bugs/1/cases/2, bugs.edit",
            // api automation
            "GET, /api/automation/api/definitions, api.view",
            "POST, /api/automation/api/definitions, api.create",
            "POST, /api/automation/api/definitions/1/debug-run, api.execute",
            "GET, /api/automation/api/environments, config.view",
            "POST, /api/automation/api/variable-sets, config.manage",
            // web ui automation
            "GET, /api/automation/web/cases, webui.view",
            "PUT, /api/automation/web/cases/1, webui.edit",
            "DELETE, /api/automation/web/cases/1, webui.delete",
            "POST, /api/automation/web/cases/1/run, webui.execute",
            "GET, /api/automation/web/environments, config.view",
            "POST, /api/automation/web/variables, config.manage",
            // tasks
            "GET, /api/tasks, tasks.view",
            "GET, /api/tasks/1, tasks.view",
            "POST, /api/tasks/1/transition, tasks.execute",
            // reports / shares
            "GET, /api/reports/1, reports.view",
            "POST, /api/report-shares, reports.share",
            "DELETE, /api/report-shares/1, reports.share",
            "GET, /api/reports/1/export, reports.export",
            // settings -> config
            "GET, /api/settings/ai-providers, config.view",
            "PUT, /api/settings/ai-providers/1, config.manage",
            "DELETE, /api/settings/ai-providers/1, config.manage",
            // test management
            "GET, /api/test-management/versions, test_management.view",
            "POST, /api/test-management/versions, test_management.create",
            "POST, /api/test-management/versions/1/transition, test_management.release",
            "GET, /api/test-management/plans/1/report/pdf, test_management.export",
            "POST, /api/test-management/plans/1/cases/2/results, test_management.execute",
            "DELETE, /api/test-management/plans/1/cases/2/evidence/3, test_management.execute",
            "POST, /api/test-management/requirements/1/review/start, test_management.review",
            "POST, /api/test-management/plans/1/report/sign, test_management.review",
            // trailing slash is normalized
            "GET, /api/cases/, cases.view",
            "GET, /api/automation/api/definitions/, api.view",
            // HEAD behaves like GET
            "HEAD, /api/cases, cases.view",
            "HEAD, /api/reports/1/export, reports.export",
            "HEAD, /api/bugs, bugs.view",
            // multiple trailing slashes are normalized
            "GET, /api/cases///, cases.view",
            "GET, /api/tasks///, tasks.view",
            // base paths without trailing slash map to their own module
            "GET, /api/reports, reports.view",
            "GET, /api/report-shares, reports.view",
            "DELETE, /api/report-shares/1, reports.share",
            "POST, /api/report-shares/1/regenerate, reports.share",
            "GET, /api/settings, config.view",
            "POST, /api/settings/ai-providers, config.manage",
            "GET, /api/bugs, bugs.view",
            "POST, /api/bugs, bugs.create",
            // export / share / attachment & evidence delete boundaries
            "GET, /api/cases/export, cases.export",
            "GET, /api/automation/api/reports/export, api.export",
            "GET, /api/reports/1/share, reports.view",
            "POST, /api/reports/1/shares, reports.share",
            "DELETE, /api/test-management/plans/1/cases/2/evidence/3, test_management.execute",
            "DELETE, /api/test-management/plans/1/cases/2/defects/3, test_management.execute",
            "DELETE, /api/bugs/1/attachments/2, bugs.edit",
            "DELETE, /api/bugs/1/comments/2, bugs.edit",
            // unknown paths fall back to the cases module with a creation action for non-GET
            "GET, /api/unknown, cases.view",
            "POST, /api/unknown, cases.create"
    })
    void resolvesExpectedPermissionCode(String method, String uri, String expectedPermission) {
        assertThat(WorkspacePermissionRuleResolver.resolvePermissionCode(method, uri))
                .isEqualTo(expectedPermission);
    }

    @ParameterizedTest
    @CsvSource({
            "/api/cases/, /api/cases",
            "/api/cases, /api/cases",
            "/, /"
    })
    void normalizesTrailingSlash(String raw, String expected) {
        assertThat(WorkspacePermissionRuleResolver.normalizeUri(raw)).isEqualTo(expected);
    }
}

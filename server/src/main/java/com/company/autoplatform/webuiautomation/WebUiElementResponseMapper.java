package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

/**
 * Response mapping, counting and quality-check helpers for {@link WebUiElementDomainService}.
 */
@Component
public class WebUiElementResponseMapper {

    private final WebUiElementMapper elementMapper;
    private final WebUiElementModuleMapper moduleMapper;
    private final WebUiElementPageMapper pageMapper;
    private final WebUiElementGroupMapper groupMapper;
    private final WebUiCaseStepMapper caseStepMapper;
    private final WebUiCaseTemplateStepMapper templateStepMapper;
    private final WorkspaceService workspaceService;
    private final WebUiLocatorContextSupport locatorContextSupport;

    public WebUiElementResponseMapper(
            WebUiElementMapper elementMapper,
            WebUiElementModuleMapper moduleMapper,
            WebUiElementPageMapper pageMapper,
            WebUiElementGroupMapper groupMapper,
            WebUiCaseStepMapper caseStepMapper,
            WebUiCaseTemplateStepMapper templateStepMapper,
            WorkspaceService workspaceService,
            WebUiLocatorContextSupport locatorContextSupport
    ) {
        this.elementMapper = elementMapper;
        this.moduleMapper = moduleMapper;
        this.pageMapper = pageMapper;
        this.groupMapper = groupMapper;
        this.caseStepMapper = caseStepMapper;
        this.templateStepMapper = templateStepMapper;
        this.workspaceService = workspaceService;
        this.locatorContextSupport = locatorContextSupport;
    }

WebUiElementItem toElementItem(WebUiElementEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return new WebUiElementItem(
            entity.getId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getPageId(),
            entity.getGroupId(),
            entity.getPageName(),
            entity.getGroupName(),
            entity.getElementName(),
            entity.getLocatorType(),
            entity.getLocatorValue(),
            locatorContextSupport.framePath(entity.getLocatorContextJson()),
            locatorContextSupport.shadowPath(entity.getLocatorContextJson()),
            entity.getDescription(),
            entity.getStatus(),
            entity.getLastValidateResult(),
            entity.getLastValidateAt(),
            entity.getLastValidateMessage(),
            entity.getLastMatchCount(),
            entity.getLastLocalRunnerRunId(),
            entity.getCollectTaskId(),
            entity.getCollectSource(),
            entity.getCollectConfidence(),
            entity.getCollectValidationStatus(),
            entity.getCollectMatchCount(),
            entity.getCollectValidationMessage(),
            entity.getCollectScreenshotBase64(),
            entity.getCreatedAt(),
            entity.getUpdatedAt(),
            countUsage(entity.getId())
    );
}

WebUiElementPageItem toPageItem(WebUiElementPageEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    WebUiElementModuleEntity module = entity.getModuleId() == null ? ensureDefaultModule(entity.getWorkspaceId()) : moduleMapper.selectById(entity.getModuleId());
    if (entity.getModuleId() == null || module == null) {
        module = ensureDefaultModule(entity.getWorkspaceId());
        entity.setModuleId(module.getId());
        entity.setUpdatedAt(LocalDateTime.now());
        pageMapper.updateById(entity);
    }
    return new WebUiElementPageItem(
            entity.getId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            module.getId(),
            module.getModuleName(),
            entity.getPageName(),
            entity.getPagePath(),
            entity.getDescription(),
            entity.getSortOrder(),
            entity.getStatus(),
            countGroupsByPage(entity.getId()),
            countElementsByPage(entity.getId()),
            entity.getCreatedAt(),
            entity.getUpdatedAt()
    );
}

WebUiElementModuleItem toModuleItem(WebUiElementModuleEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return new WebUiElementModuleItem(
            entity.getId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getModuleName(),
            entity.getDescription(),
            entity.getSortOrder(),
            entity.getStatus(),
            countPagesByModule(entity.getId()),
            countElementsByModule(entity.getId()),
            entity.getCreatedAt(),
            entity.getUpdatedAt()
    );
}

WebUiElementGroupItem toGroupItem(WebUiElementGroupEntity entity) {
    WorkspaceEntity workspace = workspaceService.requireWorkspaceById(entity.getWorkspaceId());
    return new WebUiElementGroupItem(
            entity.getId(),
            entity.getPageId(),
            workspace.getWorkspaceCode(),
            workspace.getWorkspaceName(),
            entity.getGroupName(),
            entity.getDescription(),
            entity.getSortOrder(),
            entity.getStatus(),
            countElementsByGroup(entity.getId()),
            entity.getCreatedAt(),
            entity.getUpdatedAt()
    );
}

int countUsage(Long elementId) {
    Long caseStepCount = caseStepMapper.selectCount(new LambdaQueryWrapper<WebUiCaseStepEntity>()
            .eq(WebUiCaseStepEntity::getElementId, elementId));
    Long templateStepCount = templateStepMapper.selectCount(new LambdaQueryWrapper<WebUiCaseTemplateStepEntity>()
            .eq(WebUiCaseTemplateStepEntity::getElementId, elementId));
    return Math.toIntExact((caseStepCount == null ? 0 : caseStepCount) + (templateStepCount == null ? 0 : templateStepCount));
}

int countGroupsByPage(Long pageId) {
    Long count = groupMapper.selectCount(new LambdaQueryWrapper<WebUiElementGroupEntity>()
            .eq(WebUiElementGroupEntity::getPageId, pageId));
    return count == null ? 0 : Math.toIntExact(count);
}

int countPagesByModule(Long moduleId) {
    Long count = pageMapper.selectCount(new LambdaQueryWrapper<WebUiElementPageEntity>()
            .eq(WebUiElementPageEntity::getModuleId, moduleId));
    return count == null ? 0 : Math.toIntExact(count);
}

int countElementsByModule(Long moduleId) {
    List<Long> pageIds = pageMapper.selectList(new LambdaQueryWrapper<WebUiElementPageEntity>()
                    .select(WebUiElementPageEntity::getId)
                    .eq(WebUiElementPageEntity::getModuleId, moduleId))
            .stream()
            .map(WebUiElementPageEntity::getId)
            .toList();
    if (pageIds.isEmpty()) {
        return 0;
    }
    Long count = elementMapper.selectCount(new LambdaQueryWrapper<WebUiElementEntity>()
            .in(WebUiElementEntity::getPageId, pageIds));
    return count == null ? 0 : Math.toIntExact(count);
}

int countElementsByPage(Long pageId) {
    Long count = elementMapper.selectCount(new LambdaQueryWrapper<WebUiElementEntity>()
            .eq(WebUiElementEntity::getPageId, pageId));
    return count == null ? 0 : Math.toIntExact(count);
}

int countElementsByGroup(Long groupId) {
    Long count = elementMapper.selectCount(new LambdaQueryWrapper<WebUiElementEntity>()
            .eq(WebUiElementEntity::getGroupId, groupId));
    return count == null ? 0 : Math.toIntExact(count);
}

List<Long> normalizeElementIds(List<Long> elementIds) {
    if (elementIds == null || elementIds.isEmpty()) {
        throw new BadRequestException("Element ids cannot be empty");
    }
    List<Long> normalized = elementIds.stream()
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();
    if (normalized.isEmpty()) {
        throw new BadRequestException("Element ids cannot be empty");
    }
    return normalized;
}

List<WebUiElementQualityIssue> buildQualityIssues(WebUiElementItem item) {
    java.util.ArrayList<WebUiElementQualityIssue> issues = new java.util.ArrayList<>();
    if (blankToNull(item.locatorValue()) == null) {
        issues.add(toQualityIssue(item, "empty-locator", "HIGH", "定位器为空", "该元素没有可执行的定位值，运行时一定无法定位。"));
    }
    if ("FAILED".equals(item.lastValidateResult())) {
        issues.add(toQualityIssue(item, "validate-failed", "HIGH", "最近验证失败",
                blankToNull(item.lastValidateMessage()) == null ? "最近一次验证未找到元素，建议重新确认页面和定位器。" : item.lastValidateMessage()));
    }
    if (isBroadLocator(item)) {
        issues.add(toQualityIssue(item, "broad-locator", "MEDIUM", "定位器过宽", "定位器可能匹配到多个通用组件，建议补充唯一属性、文本或层级约束。"));
    }
    if (isValidateTooOld(item.lastValidateAt())) {
        issues.add(toQualityIssue(item, "validate-old", "MEDIUM", item.lastValidateAt() == null ? "从未验证" : "长时间未验证", "建议在当前环境重新验证一次，避免页面改版后元素失效。"));
    }
    if (item.groupId() == null && blankToNull(item.groupName()) == null) {
        issues.add(toQualityIssue(item, "no-group", "LOW", "未归入分组", "元素没有归入页面分组，元素数量增多后会影响维护效率。"));
    }
    if (item.usageCount() == null || item.usageCount() == 0) {
        issues.add(toQualityIssue(item, "unused", "LOW", "暂无引用", "该元素暂未被用例或模板引用，可确认是否为备用元素或冗余元素。"));
    }
    return issues;
}

WebUiElementQualityIssue toQualityIssue(WebUiElementItem item, String type, String level, String title, String description) {
    return new WebUiElementQualityIssue(
            item.id() + "-" + type,
            level,
            title,
            description,
            item.id(),
            item.elementName(),
            item.pageId(),
            item.groupId(),
            item.pageName(),
            item.groupName(),
            item.locatorType(),
            item.locatorValue(),
            item.usageCount(),
            item.lastValidateResult(),
            item.lastValidateAt()
    );
}

boolean isBroadLocator(WebUiElementItem item) {
    String locator = blankToNull(item.locatorValue());
    if (locator == null) {
        return false;
    }
    String normalized = locator.toLowerCase(Locale.ROOT);
    if ("CSS".equals(item.locatorType())) {
        return List.of(
                "button",
                "input",
                "select",
                "textarea",
                "a",
                ".el-button",
                ".el-input",
                ".el-select",
                ".el-table",
                ".el-dialog",
                ".ant-btn",
                ".ant-input"
        ).contains(normalized);
    }
    if ("XPATH".equals(item.locatorType())) {
        return List.of("//button", "//input", "//a", "//*").contains(normalized);
    }
    return "TEXT".equals(item.locatorType()) && normalized.length() <= 1;
}

boolean isValidateTooOld(LocalDateTime validateAt) {
    if (validateAt == null) {
        return true;
    }
    return Duration.between(validateAt, LocalDateTime.now()).toDays() > 30;
}

Integer clampConfidence(Integer confidence) {
    if (confidence == null) {
        return null;
    }
    return Math.max(0, Math.min(100, confidence));
}

int safePageNo(Integer pageNo) {
    return pageNo == null || pageNo < 1 ? 1 : pageNo;
}

int safePageSize(Integer pageSize, int total) {
    return pageSize == null || pageSize < 1 ? 10 : pageSize;
}

WebUiElementModuleEntity ensureDefaultModule(Long workspaceId) {
    WebUiElementModuleEntity existing = moduleMapper.selectOne(new LambdaQueryWrapper<WebUiElementModuleEntity>()
            .eq(WebUiElementModuleEntity::getWorkspaceId, workspaceId)
            .eq(WebUiElementModuleEntity::getModuleName, "默认模块")
            .last("LIMIT 1"));
    if (existing != null) {
        return existing;
    }
    WebUiElementModuleEntity created = new WebUiElementModuleEntity();
    created.setWorkspaceId(workspaceId);
    created.setModuleName("默认模块");
    created.setDescription("系统自动创建，用于承载未指定模块的页面对象");
    created.setSortOrder(0);
    created.setStatus("ENABLED");
    LocalDateTime now = LocalDateTime.now();
    created.setCreatedAt(now);
    created.setUpdatedAt(now);
    moduleMapper.insert(created);
    return created;
}
}

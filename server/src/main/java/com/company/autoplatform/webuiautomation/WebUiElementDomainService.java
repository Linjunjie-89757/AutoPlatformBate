package com.company.autoplatform.webuiautomation;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.autoplatform.apiautomation.ApiWorkspaceScopeSupport;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.common.NotFoundException;
import com.company.autoplatform.common.PageResponse;
import com.company.autoplatform.workspace.WorkspaceEntity;
import com.company.autoplatform.workspace.WorkspaceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.*;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.*;

@Service
public class WebUiElementDomainService {

    private final WebUiElementMapper elementMapper;
    private final WebUiElementModuleMapper moduleMapper;
    private final WebUiElementPageMapper pageMapper;
    private final WebUiElementGroupMapper groupMapper;
    private final WebUiCaseStepMapper caseStepMapper;
    private final WebUiCaseMapper caseMapper;
    private final WebUiCaseTemplateStepMapper templateStepMapper;
    private final WebUiCaseTemplateMapper templateMapper;
    private final WorkspaceService workspaceService;
    private final ApiWorkspaceScopeSupport workspaceScopeSupport;
    private final WebUiLocatorValidationRunner locatorValidationRunner;
    private final WebUiLocatorContextSupport locatorContextSupport;
    private final WebUiElementResponseMapper responseMapper;

    public WebUiElementDomainService(
            WebUiElementMapper elementMapper,
            WebUiElementModuleMapper moduleMapper,
            WebUiElementPageMapper pageMapper,
            WebUiElementGroupMapper groupMapper,
            WebUiCaseStepMapper caseStepMapper,
            WebUiCaseMapper caseMapper,
            WebUiCaseTemplateStepMapper templateStepMapper,
            WebUiCaseTemplateMapper templateMapper,
            WorkspaceService workspaceService,
            ApiWorkspaceScopeSupport workspaceScopeSupport,
            WebUiLocatorValidationRunner locatorValidationRunner,
            WebUiLocatorContextSupport locatorContextSupport,
            WebUiElementResponseMapper responseMapper
    ) {
        this.elementMapper = elementMapper;
        this.moduleMapper = moduleMapper;
        this.pageMapper = pageMapper;
        this.groupMapper = groupMapper;
        this.caseStepMapper = caseStepMapper;
        this.caseMapper = caseMapper;
        this.templateStepMapper = templateStepMapper;
        this.templateMapper = templateMapper;
        this.workspaceService = workspaceService;
        this.workspaceScopeSupport = workspaceScopeSupport;
        this.locatorValidationRunner = locatorValidationRunner;
        this.locatorContextSupport = locatorContextSupport;
        this.responseMapper = responseMapper;
    }

    public PageResponse<WebUiElementItem> listElements(
            String workspaceCode,
            String keyword,
            Long moduleId,
            Long pageId,
            Long groupId,
            String pageName,
            String groupName,
            String status,
            Long collectTaskId,
            Integer pageNo,
            Integer pageSize
    ) {
        LambdaQueryWrapper<WebUiElementEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiElementEntity::getWorkspaceId, workspaceCode);
        if (moduleId != null) {
            List<Long> pageIds = pageMapper.selectList(new LambdaQueryWrapper<WebUiElementPageEntity>()
                            .select(WebUiElementPageEntity::getId)
                            .eq(WebUiElementPageEntity::getModuleId, moduleId))
                    .stream()
                    .map(WebUiElementPageEntity::getId)
                    .toList();
            if (pageIds.isEmpty()) {
                return PageResponse.of(List.of(), 0, responseMapper.safePageNo(pageNo), responseMapper.safePageSize(pageSize, 0));
            }
            query.in(WebUiElementEntity::getPageId, pageIds);
        }
        if (pageId != null) {
            query.eq(WebUiElementEntity::getPageId, pageId);
        }
        if (groupId != null) {
            query.eq(WebUiElementEntity::getGroupId, groupId);
        }
        String trimmedKeyword = blankToNull(keyword);
        if (trimmedKeyword != null) {
            query.and(wrapper -> wrapper
                    .like(WebUiElementEntity::getElementName, trimmedKeyword)
                    .or()
                    .like(WebUiElementEntity::getLocatorValue, trimmedKeyword)
                    .or()
                    .like(WebUiElementEntity::getDescription, trimmedKeyword));
        }
        String trimmedPageName = blankToNull(pageName);
        if (trimmedPageName != null) {
            query.eq(WebUiElementEntity::getPageName, trimmedPageName);
        }
        String trimmedGroupName = blankToNull(groupName);
        if (trimmedGroupName != null) {
            query.eq(WebUiElementEntity::getGroupName, trimmedGroupName);
        }
        String normalizedStatus = blankToNull(status) == null ? null : normalizeStatus(status);
        if (normalizedStatus != null) {
            query.eq(WebUiElementEntity::getStatus, normalizedStatus);
        }
        if (collectTaskId != null) {
            query.eq(WebUiElementEntity::getCollectTaskId, collectTaskId);
        }
        int safePageNo = responseMapper.safePageNo(pageNo);
        LambdaQueryWrapper<WebUiElementEntity> orderedQuery = query
                .orderByAsc(WebUiElementEntity::getPageName)
                .orderByAsc(WebUiElementEntity::getGroupName)
                .orderByDesc(WebUiElementEntity::getUpdatedAt);
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        Page<WebUiElementEntity> page = elementMapper.selectPage(
                new Page<>(safePageNo, safePageSize), orderedQuery);
        List<WebUiElementItem> items = page.getRecords().stream()
                .map(responseMapper::toElementItem)
                .toList();
        return PageResponse.of(items, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public WebUiElementQualityCheckResult checkElementQuality(
            String workspaceCode,
            String keyword,
            Long moduleId,
            Long pageId,
            Long groupId,
            String pageName,
            String groupName,
            String status,
            Integer pageNo,
            Integer pageSize
    ) {
        PageResponse<WebUiElementItem> page = listElements(
                workspaceCode,
                keyword,
                moduleId,
                pageId,
                groupId,
                pageName,
                groupName,
                status,
                null,
                pageNo,
                pageSize == null ? 500 : pageSize
        );
        List<WebUiElementQualityIssue> issues = page.items().stream()
                .flatMap(item -> responseMapper.buildQualityIssues(item).stream())
                .toList();
        int highRiskCount = Math.toIntExact(issues.stream().filter(issue -> "HIGH".equals(issue.level())).count());
        int mediumRiskCount = Math.toIntExact(issues.stream().filter(issue -> "MEDIUM".equals(issue.level())).count());
        int lowRiskCount = Math.toIntExact(issues.stream().filter(issue -> "LOW".equals(issue.level())).count());
        return new WebUiElementQualityCheckResult(page.items().size(), highRiskCount, mediumRiskCount, lowRiskCount, issues);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementBatchResult batchUpdateStatus(String workspaceCode, BatchUpdateWebUiElementStatusRequest request) {
        List<Long> elementIds = responseMapper.normalizeElementIds(request.elementIds());
        String status = normalizeStatus(request.status());
        LocalDateTime now = LocalDateTime.now();
        int updatedCount = 0;
        for (Long id : elementIds) {
            WebUiElementEntity entity = requireElement(id);
            workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot edit the web UI element");
            workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
            entity.setStatus(status);
            entity.setUpdatedAt(now);
            elementMapper.updateById(entity);
            updatedCount += 1;
        }
        return new WebUiElementBatchResult(elementIds.size(), updatedCount, 0, 0, List.of());
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementBatchResult batchMoveElements(String workspaceCode, BatchMoveWebUiElementRequest request) {
        List<Long> elementIds = responseMapper.normalizeElementIds(request.elementIds());
        WebUiElementPageEntity page = requirePage(request.pageId());
        workspaceScopeSupport.validateReadable(page.getWorkspaceId(), workspaceCode, "Current workspace cannot move elements to this web UI element page");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(page.getWorkspaceId()).getWorkspaceCode());
        WebUiElementGroupEntity group = request.groupId() == null ? null : requireGroup(request.groupId());
        if (group != null) {
            if (!group.getWorkspaceId().equals(page.getWorkspaceId())) {
                throw new BadRequestException("Element group does not exist in current workspace");
            }
            if (!group.getPageId().equals(page.getId())) {
                throw new BadRequestException("Element group does not belong to selected page");
            }
        }

        LocalDateTime now = LocalDateTime.now();
        int updatedCount = 0;
        for (Long id : elementIds) {
            WebUiElementEntity entity = requireElement(id);
            workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot move the web UI element");
            if (!entity.getWorkspaceId().equals(page.getWorkspaceId())) {
                throw new BadRequestException("Cannot move a web UI element to another workspace");
            }
            entity.setPageId(page.getId());
            entity.setPageName(page.getPageName());
            entity.setGroupId(group == null ? null : group.getId());
            entity.setGroupName(group == null ? null : group.getGroupName());
            entity.setUpdatedAt(now);
            elementMapper.updateById(entity);
            updatedCount += 1;
        }
        return new WebUiElementBatchResult(elementIds.size(), updatedCount, 0, 0, List.of());
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementBatchResult batchDeleteElements(String workspaceCode, BatchDeleteWebUiElementRequest request) {
        List<Long> elementIds = responseMapper.normalizeElementIds(request.elementIds());
        List<WebUiElementBatchBlockedItem> blockedItems = elementIds.stream()
                .map(id -> {
                    WebUiElementEntity entity = requireElement(id);
                    workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot delete the web UI element");
                    int usageCount = responseMapper.countUsage(id);
                    if (usageCount <= 0) {
                        return null;
                    }
                    return new WebUiElementBatchBlockedItem(id, entity.getElementName(), usageCount, "元素仍被用例或模板引用");
                })
                .filter(java.util.Objects::nonNull)
                .toList();
        if (!blockedItems.isEmpty()) {
            return new WebUiElementBatchResult(elementIds.size(), 0, 0, blockedItems.size(), blockedItems);
        }

        int deletedCount = 0;
        for (Long id : elementIds) {
            WebUiElementEntity entity = requireElement(id);
            workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot delete the web UI element");
            workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
            elementMapper.deleteById(id);
            deletedCount += 1;
        }
        return new WebUiElementBatchResult(elementIds.size(), 0, deletedCount, 0, List.of());
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementBatchValidateResult batchValidateElements(String workspaceCode, BatchValidateWebUiElementRequest request) {
        List<Long> elementIds = responseMapper.normalizeElementIds(request.elementIds());
        String baseUrl = request.baseUrl().trim();
        String browserType = normalizeBrowserType(request.browserType());
        boolean headless = request.headless() == null || request.headless();
        int timeoutMs = normalizeStepTimeout(request.timeoutMs());

        List<WebUiElementValidateResultItem> results = elementIds.stream()
                .map(id -> {
                    WebUiElementEntity entity = requireElement(id);
                    workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot validate the web UI element");
                    return validateElementEntity(entity, baseUrl, browserType, headless, timeoutMs);
                })
                .toList();
        int passedCount = Math.toIntExact(results.stream().filter(WebUiElementValidateResultItem::matched).count());
        int failedCount = results.size() - passedCount;
        return new WebUiElementBatchValidateResult(results.size(), passedCount, failedCount, results);
    }

    public PageResponse<WebUiElementPageItem> listPages(String workspaceCode) {
        LambdaQueryWrapper<WebUiElementPageEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiElementPageEntity::getWorkspaceId, workspaceCode);
        List<WebUiElementPageItem> items = pageMapper.selectList(query
                        .orderByAsc(WebUiElementPageEntity::getModuleId)
                        .orderByAsc(WebUiElementPageEntity::getSortOrder)
                        .orderByAsc(WebUiElementPageEntity::getId))
                .stream()
                .map(responseMapper::toPageItem)
                .toList();
        return PageResponse.of(items, items.size(), 1, items.isEmpty() ? 1 : items.size());
    }

    public PageResponse<WebUiElementModuleItem> listModules(String workspaceCode) {
        LambdaQueryWrapper<WebUiElementModuleEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiElementModuleEntity::getWorkspaceId, workspaceCode);
        List<WebUiElementModuleItem> items = moduleMapper.selectList(query
                        .orderByAsc(WebUiElementModuleEntity::getSortOrder)
                        .orderByAsc(WebUiElementModuleEntity::getId))
                .stream()
                .map(responseMapper::toModuleItem)
                .toList();
        return PageResponse.of(items, items.size(), 1, items.isEmpty() ? 1 : items.size());
    }

    public PageResponse<WebUiElementGroupItem> listGroups(String workspaceCode, Long pageId) {
        LambdaQueryWrapper<WebUiElementGroupEntity> query = new LambdaQueryWrapper<>();
        workspaceScopeSupport.applyWorkspaceScope(query, WebUiElementGroupEntity::getWorkspaceId, workspaceCode);
        if (pageId != null) {
            query.eq(WebUiElementGroupEntity::getPageId, pageId);
        }
        List<WebUiElementGroupItem> items = groupMapper.selectList(query
                        .orderByAsc(WebUiElementGroupEntity::getSortOrder)
                        .orderByAsc(WebUiElementGroupEntity::getId))
                .stream()
                .map(responseMapper::toGroupItem)
                .toList();
        return PageResponse.of(items, items.size(), 1, items.isEmpty() ? 1 : items.size());
    }

    public List<WebUiElementTreeNode> getElementTree(String workspaceCode) {
        List<WebUiElementPageItem> pages = listPages(workspaceCode).items();
        return pages.stream()
                .map(page -> new WebUiElementTreeNode(
                        "page-" + page.id(),
                        page.id(),
                        "PAGE",
                        page.pageName(),
                        page.elementCount(),
                        listGroups(workspaceCode, page.id()).items().stream()
                                .map(group -> new WebUiElementTreeNode(
                                        "group-" + group.id(),
                                        group.id(),
                                        "GROUP",
                                        group.groupName(),
                                        group.elementCount(),
                                        List.of()
                                ))
                                .toList()
                ))
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementPageItem createPage(String headerWorkspaceCode, SaveWebUiElementPageRequest request) {
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        WebUiElementPageEntity entity = new WebUiElementPageEntity();
        fillPageEntity(entity, workspace.getId(), request);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        pageMapper.insert(entity);
        return responseMapper.toPageItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementModuleItem createModule(String headerWorkspaceCode, SaveWebUiElementModuleRequest request) {
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        WebUiElementModuleEntity entity = new WebUiElementModuleEntity();
        fillModuleEntity(entity, workspace.getId(), request);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        moduleMapper.insert(entity);
        return responseMapper.toModuleItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementPageItem updatePage(Long id, String headerWorkspaceCode, SaveWebUiElementPageRequest request) {
        WebUiElementPageEntity entity = requirePage(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), headerWorkspaceCode, "Current workspace cannot edit the web UI element page");
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        if (!entity.getWorkspaceId().equals(workspace.getId())) {
            throw new BadRequestException("Cannot move a web UI element page to another workspace");
        }
        fillPageEntity(entity, workspace.getId(), request);
        entity.setUpdatedAt(LocalDateTime.now());
        pageMapper.updateById(entity);
        refreshElementPageSnapshot(entity);
        return responseMapper.toPageItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deletePage(Long id, String workspaceCode) {
        WebUiElementPageEntity entity = requirePage(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot delete the web UI element page");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
        if (responseMapper.countGroupsByPage(id) > 0 || responseMapper.countElementsByPage(id) > 0) {
            throw new BadRequestException("Element page contains groups or elements and cannot be deleted");
        }
        pageMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementGroupItem createGroup(String headerWorkspaceCode, SaveWebUiElementGroupRequest request) {
        WebUiElementPageEntity page = requirePage(request.pageId());
        workspaceScopeSupport.validateReadable(page.getWorkspaceId(), headerWorkspaceCode, "Current workspace cannot create group under this web UI element page");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(page.getWorkspaceId()).getWorkspaceCode());
        WebUiElementGroupEntity entity = new WebUiElementGroupEntity();
        fillGroupEntity(entity, page, request);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        groupMapper.insert(entity);
        return responseMapper.toGroupItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementGroupItem updateGroup(Long id, String headerWorkspaceCode, SaveWebUiElementGroupRequest request) {
        WebUiElementGroupEntity entity = requireGroup(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), headerWorkspaceCode, "Current workspace cannot edit the web UI element group");
        WebUiElementPageEntity page = requirePage(request.pageId() == null ? entity.getPageId() : request.pageId());
        if (!entity.getWorkspaceId().equals(page.getWorkspaceId())) {
            throw new BadRequestException("Cannot move a web UI element group to another workspace");
        }
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
        fillGroupEntity(entity, page, request);
        entity.setUpdatedAt(LocalDateTime.now());
        groupMapper.updateById(entity);
        refreshElementGroupSnapshot(entity);
        return responseMapper.toGroupItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteGroup(Long id, String workspaceCode) {
        WebUiElementGroupEntity entity = requireGroup(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot delete the web UI element group");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
        if (responseMapper.countElementsByGroup(id) > 0) {
            throw new BadRequestException("Element group contains elements and cannot be deleted");
        }
        groupMapper.deleteById(id);
    }

    public WebUiElementItem getElement(Long id, String workspaceCode) {
        WebUiElementEntity entity = requireElement(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot access the web UI element");
        return responseMapper.toElementItem(entity);
    }

    public List<WebUiElementReferenceItem> listElementReferences(Long id, String workspaceCode) {
        WebUiElementEntity element = requireElement(id);
        workspaceScopeSupport.validateReadable(element.getWorkspaceId(), workspaceCode, "Current workspace cannot access the web UI element references");

        List<WebUiElementReferenceItem> caseReferences = caseStepMapper.selectList(new LambdaQueryWrapper<WebUiCaseStepEntity>()
                        .eq(WebUiCaseStepEntity::getElementId, id)
                        .orderByAsc(WebUiCaseStepEntity::getCaseId)
                        .orderByAsc(WebUiCaseStepEntity::getSortOrder))
                .stream()
                .map(step -> {
                    WebUiCaseEntity webCase = caseMapper.selectById(step.getCaseId());
                    if (webCase == null || !element.getWorkspaceId().equals(webCase.getWorkspaceId())) {
                        return null;
                    }
                    return new WebUiElementReferenceItem(
                            "CASE",
                            webCase.getId(),
                            webCase.getCaseName(),
                            webCase.getModuleName(),
                            step.getId(),
                            step.getStepName(),
                            step.getStepType(),
                            step.getLocatorType(),
                            step.getLocatorValue(),
                            step.getEnabled(),
                            step.getSortOrder(),
                            step.getUpdatedAt()
                    );
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        List<WebUiElementReferenceItem> templateReferences = templateStepMapper.selectList(new LambdaQueryWrapper<WebUiCaseTemplateStepEntity>()
                        .eq(WebUiCaseTemplateStepEntity::getElementId, id)
                        .orderByAsc(WebUiCaseTemplateStepEntity::getTemplateId)
                        .orderByAsc(WebUiCaseTemplateStepEntity::getSortOrder))
                .stream()
                .map(step -> {
                    WebUiCaseTemplateEntity template = templateMapper.selectById(step.getTemplateId());
                    if (template == null || !element.getWorkspaceId().equals(template.getWorkspaceId())) {
                        return null;
                    }
                    return new WebUiElementReferenceItem(
                            "TEMPLATE",
                            template.getId(),
                            template.getTemplateName(),
                            template.getModuleName(),
                            step.getId(),
                            step.getStepName(),
                            step.getStepType(),
                            step.getLocatorType(),
                            step.getLocatorValue(),
                            step.getEnabled(),
                            step.getSortOrder(),
                            step.getUpdatedAt()
                    );
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        return java.util.stream.Stream.concat(caseReferences.stream(), templateReferences.stream()).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementReferenceSyncResult syncElementReferenceLocators(Long id, String workspaceCode) {
        WebUiElementEntity element = requireElement(id);
        workspaceScopeSupport.validateReadable(element.getWorkspaceId(), workspaceCode, "Current workspace cannot sync the web UI element references");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(element.getWorkspaceId()).getWorkspaceCode());

        LocalDateTime now = LocalDateTime.now();
        int caseStepCount = 0;
        for (WebUiCaseStepEntity step : caseStepMapper.selectList(new LambdaQueryWrapper<WebUiCaseStepEntity>()
                .eq(WebUiCaseStepEntity::getElementId, id))) {
            WebUiCaseEntity webCase = caseMapper.selectById(step.getCaseId());
            if (webCase == null || !element.getWorkspaceId().equals(webCase.getWorkspaceId())) {
                continue;
            }
            step.setLocatorType(element.getLocatorType());
            step.setLocatorValue(element.getLocatorValue());
            step.setLocatorContextJson(element.getLocatorContextJson());
            step.setUpdatedAt(now);
            caseStepMapper.updateById(step);
            caseStepCount += 1;
        }

        int templateStepCount = 0;
        for (WebUiCaseTemplateStepEntity step : templateStepMapper.selectList(new LambdaQueryWrapper<WebUiCaseTemplateStepEntity>()
                .eq(WebUiCaseTemplateStepEntity::getElementId, id))) {
            WebUiCaseTemplateEntity template = templateMapper.selectById(step.getTemplateId());
            if (template == null || !element.getWorkspaceId().equals(template.getWorkspaceId())) {
                continue;
            }
            step.setLocatorType(element.getLocatorType());
            step.setLocatorValue(element.getLocatorValue());
            step.setLocatorContextJson(element.getLocatorContextJson());
            step.setUpdatedAt(now);
            templateStepMapper.updateById(step);
            templateStepCount += 1;
        }

        return new WebUiElementReferenceSyncResult(caseStepCount, templateStepCount, caseStepCount + templateStepCount);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementItem createElement(String headerWorkspaceCode, SaveWebUiElementRequest request) {
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        WebUiElementEntity entity = new WebUiElementEntity();
        fillElementEntity(entity, workspace.getId(), request);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        elementMapper.insert(entity);
        return responseMapper.toElementItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public WebUiElementItem updateElement(Long id, String headerWorkspaceCode, SaveWebUiElementRequest request) {
        WebUiElementEntity entity = requireElement(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), headerWorkspaceCode, "Current workspace cannot edit the web UI element");
        WorkspaceEntity workspace = workspaceService.requireWritableWorkspace(
                workspaceService.resolveTargetWorkspace(headerWorkspaceCode, request.workspaceCode()));
        if (!entity.getWorkspaceId().equals(workspace.getId())) {
            throw new BadRequestException("Cannot move a web UI element to another workspace");
        }
        fillElementEntity(entity, workspace.getId(), request);
        entity.setUpdatedAt(LocalDateTime.now());
        elementMapper.updateById(entity);
        return responseMapper.toElementItem(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteElement(Long id, String workspaceCode) {
        WebUiElementEntity entity = requireElement(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot delete the web UI element");
        workspaceService.requireWritableWorkspace(workspaceService.requireWorkspaceById(entity.getWorkspaceId()).getWorkspaceCode());
        int usageCount = responseMapper.countUsage(id);
        if (usageCount > 0) {
            throw new BadRequestException("Element is referenced by " + usageCount + " web UI steps and cannot be deleted");
        }
        elementMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ValidateWebUiLocatorResponse validateElement(Long id, String workspaceCode, ValidateWebUiElementRequest request) {
        WebUiElementEntity entity = requireElement(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot validate the web UI element");
        WebUiElementValidateResultItem result = validateElementEntity(
                entity,
                request.baseUrl().trim(),
                normalizeBrowserType(request.browserType()),
                request.headless() == null || request.headless(),
                normalizeStepTimeout(request.timeoutMs())
        );
        return new ValidateWebUiLocatorResponse(
                result.matched(),
                result.matchCount(),
                result.errorMessage(),
                result.screenshotBase64(),
                null
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public ValidateWebUiLocatorResponse applyLocalRunnerElementValidationResult(
            Long id,
            String workspaceCode,
            ApplyLocalRunnerElementValidationResultRequest request
    ) {
        WebUiElementEntity entity = requireElement(id);
        workspaceScopeSupport.validateReadable(entity.getWorkspaceId(), workspaceCode, "Current workspace cannot validate the web UI element");
        boolean matched = Boolean.TRUE.equals(request.matched());
        int matchCount = request.matchCount() == null ? 0 : Math.max(request.matchCount(), 0);
        entity.setLastValidateResult(matched ? "PASSED" : "FAILED");
        entity.setLastValidateAt(LocalDateTime.now());
        entity.setLastValidateMessage(blankToNull(request.errorMessage()));
        entity.setLastMatchCount(matchCount);
        entity.setLastLocalRunnerRunId(blankToNull(request.runnerRunId()));
        entity.setUpdatedAt(LocalDateTime.now());
        elementMapper.updateById(entity);
        return new ValidateWebUiLocatorResponse(
                matched,
                matchCount,
                request.errorMessage(),
                request.screenshotBase64(),
                entity.getLastLocalRunnerRunId()
        );
    }

    private WebUiElementValidateResultItem validateElementEntity(
            WebUiElementEntity entity,
            String baseUrl,
            String browserType,
            boolean headless,
            int timeoutMs
    ) {
        WebUiLocatorValidationRunner.LocatorValidationResult result = locatorValidationRunner.validate(
                new WebUiLocatorValidationRunner.LocatorValidationContext(
                        baseUrl,
                        browserType,
                        headless,
                        entity.getLocatorType(),
                        entity.getLocatorValue(),
                        timeoutMs
                )
        );
        entity.setLastValidateResult(result.matched() ? "PASSED" : "FAILED");
        entity.setLastValidateAt(LocalDateTime.now());
        entity.setLastValidateMessage(blankToNull(result.errorMessage()));
        entity.setLastMatchCount(result.matchCount());
        entity.setUpdatedAt(LocalDateTime.now());
        elementMapper.updateById(entity);
        return new WebUiElementValidateResultItem(
                entity.getId(),
                entity.getElementName(),
                result.matched(),
                result.matchCount(),
                result.errorMessage(),
                result.screenshotBytes() == null ? null : java.util.Base64.getEncoder().encodeToString(result.screenshotBytes())
        );
    }

    private void fillElementEntity(WebUiElementEntity entity, Long workspaceId, SaveWebUiElementRequest request) {
        entity.setWorkspaceId(workspaceId);
        WebUiElementPageEntity page = resolveElementPage(workspaceId, request);
        WebUiElementGroupEntity group = resolveElementGroup(workspaceId, page, request);
        entity.setPageId(page == null ? null : page.getId());
        entity.setGroupId(group == null ? null : group.getId());
        entity.setPageName(page == null ? request.pageName().trim() : page.getPageName());
        entity.setGroupName(group == null ? blankToNull(request.groupName()) : group.getGroupName());
        entity.setElementName(request.elementName().trim());
        entity.setLocatorType(normalizeLocatorType(request.locatorType()));
        entity.setLocatorValue(request.locatorValue().trim());
        entity.setLocatorContextJson(locatorContextSupport.write(request.framePath(), request.shadowPath()));
        entity.setDescription(blankToNull(request.description()));
        entity.setStatus(normalizeStatus(request.status()));
        if (request.collectTaskId() != null) {
            entity.setCollectTaskId(request.collectTaskId());
            entity.setCollectSource(blankToNull(request.collectSource()));
            entity.setCollectConfidence(responseMapper.clampConfidence(request.collectConfidence()));
            entity.setCollectValidationStatus(blankToNull(request.collectValidationStatus()));
            entity.setCollectMatchCount(request.collectMatchCount() == null ? null : Math.max(request.collectMatchCount(), 0));
            entity.setCollectValidationMessage(blankToNull(request.collectValidationMessage()));
            entity.setCollectScreenshotBase64(blankToNull(request.collectScreenshotBase64()));
        }
    }

    private WebUiElementPageEntity resolveElementPage(Long workspaceId, SaveWebUiElementRequest request) {
        if (request.pageId() == null) {
            return null;
        }
        WebUiElementPageEntity page = requirePage(request.pageId());
        if (!page.getWorkspaceId().equals(workspaceId)) {
            throw new BadRequestException("Element page does not exist in current workspace");
        }
        return page;
    }

    private WebUiElementGroupEntity resolveElementGroup(Long workspaceId, WebUiElementPageEntity page, SaveWebUiElementRequest request) {
        if (request.groupId() == null) {
            return null;
        }
        WebUiElementGroupEntity group = requireGroup(request.groupId());
        if (!group.getWorkspaceId().equals(workspaceId)) {
            throw new BadRequestException("Element group does not exist in current workspace");
        }
        if (page != null && !group.getPageId().equals(page.getId())) {
            throw new BadRequestException("Element group does not belong to selected page");
        }
        return group;
    }

    private void fillPageEntity(WebUiElementPageEntity entity, Long workspaceId, SaveWebUiElementPageRequest request) {
        entity.setWorkspaceId(workspaceId);
        WebUiElementModuleEntity module = resolvePageModule(workspaceId, request);
        entity.setModuleId(module.getId());
        entity.setPageName(request.pageName().trim());
        entity.setPagePath(blankToNull(request.pagePath()));
        entity.setDescription(blankToNull(request.description()));
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(normalizeStatus(request.status()));
    }

    private void fillModuleEntity(WebUiElementModuleEntity entity, Long workspaceId, SaveWebUiElementModuleRequest request) {
        entity.setWorkspaceId(workspaceId);
        entity.setModuleName(request.moduleName().trim());
        entity.setDescription(blankToNull(request.description()));
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(normalizeStatus(request.status()));
    }

    private void fillGroupEntity(WebUiElementGroupEntity entity, WebUiElementPageEntity page, SaveWebUiElementGroupRequest request) {
        entity.setWorkspaceId(page.getWorkspaceId());
        entity.setPageId(page.getId());
        entity.setGroupName(request.groupName().trim());
        entity.setDescription(blankToNull(request.description()));
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(normalizeStatus(request.status()));
    }

    private WebUiElementEntity requireElement(Long id) {
        WebUiElementEntity entity = elementMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI element not found");
        }
        return entity;
    }

    private WebUiElementPageEntity requirePage(Long id) {
        if (id == null) {
            throw new BadRequestException("Element page is required");
        }
        WebUiElementPageEntity entity = pageMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI element page not found");
        }
        return entity;
    }

    private WebUiElementGroupEntity requireGroup(Long id) {
        if (id == null) {
            throw new BadRequestException("Element group is required");
        }
        WebUiElementGroupEntity entity = groupMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI element group not found");
        }
        return entity;
    }

    private WebUiElementModuleEntity resolvePageModule(Long workspaceId, SaveWebUiElementPageRequest request) {
        if (request.moduleId() != null) {
            WebUiElementModuleEntity module = requireModule(request.moduleId());
            if (!module.getWorkspaceId().equals(workspaceId)) {
                throw new BadRequestException("Element module does not exist in current workspace");
            }
            return module;
        }
        String moduleName = blankToNull(request.moduleName());
        if (moduleName != null) {
            WebUiElementModuleEntity existing = moduleMapper.selectOne(new LambdaQueryWrapper<WebUiElementModuleEntity>()
                    .eq(WebUiElementModuleEntity::getWorkspaceId, workspaceId)
                    .eq(WebUiElementModuleEntity::getModuleName, moduleName)
                    .last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
            WebUiElementModuleEntity created = new WebUiElementModuleEntity();
            created.setWorkspaceId(workspaceId);
            created.setModuleName(moduleName);
            created.setDescription(null);
            created.setSortOrder(0);
            created.setStatus("ENABLED");
            LocalDateTime now = LocalDateTime.now();
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            moduleMapper.insert(created);
            return created;
        }
        return responseMapper.ensureDefaultModule(workspaceId);
    }


    private WebUiElementModuleEntity requireModule(Long id) {
        if (id == null) {
            throw new BadRequestException("Element module is required");
        }
        WebUiElementModuleEntity entity = moduleMapper.selectById(id);
        if (entity == null) {
            throw new NotFoundException("Web UI element module not found");
        }
        return entity;
    }

    private void refreshElementPageSnapshot(WebUiElementPageEntity page) {
        elementMapper.selectList(new LambdaQueryWrapper<WebUiElementEntity>()
                        .eq(WebUiElementEntity::getPageId, page.getId()))
                .forEach(element -> {
                    element.setPageName(page.getPageName());
                    element.setUpdatedAt(LocalDateTime.now());
                    elementMapper.updateById(element);
                });
    }

    private void refreshElementGroupSnapshot(WebUiElementGroupEntity group) {
        elementMapper.selectList(new LambdaQueryWrapper<WebUiElementEntity>()
                        .eq(WebUiElementEntity::getGroupId, group.getId()))
                .forEach(element -> {
                    element.setGroupName(group.getGroupName());
                    element.setUpdatedAt(LocalDateTime.now());
                    elementMapper.updateById(element);
                });
    }

}

package com.company.autoplatform.webuiautomation;

import com.company.autoplatform.common.BadRequestException;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.blankToNull;
import static com.company.autoplatform.webuiautomation.WebUiAutomationFormatSupport.normalizeBrowserType;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.CollectWebUiElementsRequest;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectCandidate;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterDetail;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectFilterSummary;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectResponse;
import static com.company.autoplatform.webuiautomation.WebUiAutomationModels.WebUiElementCollectValidationTarget;

/**
 * HTML / Playwright based element collection helpers extracted from {@link WebUiElementCollectService}.
 */
@Component
public class WebUiElementHtmlCollector {

    private static final int MAX_CANDIDATES = 120;
    private static final Pattern CSS_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]*$");

    private final WebUiElementAiEnhancer aiEnhancer;
    private final WebUiLocatorSupport locatorSupport;

    public WebUiElementHtmlCollector(WebUiElementAiEnhancer aiEnhancer, WebUiLocatorSupport locatorSupport) {
        this.aiEnhancer = aiEnhancer;
        this.locatorSupport = locatorSupport;
    }

    WebUiElementCollectResponse collectFromHtml(
            String htmlText,
            String scope,
            String source,
            CollectWebUiElementsRequest request,
            Page page
    ) {
        Document document = Jsoup.parse(htmlText);
        Map<String, WebUiElementCollectCandidate> candidates = new LinkedHashMap<>();
        collectFormControls(document, scope, candidates);
        collectButtons(document, scope, candidates);
        collectTables(document, scope, candidates);
        collectDialogs(document, scope, candidates);
        List<WebUiElementCollectCandidate> items = candidates.values()
                .stream()
                .sorted(Comparator.comparing(WebUiElementCollectCandidate::confidence).reversed())
                .limit(MAX_CANDIDATES)
                .toList();
        items = validateCandidates(page, items);
        if (items.isEmpty()) {
            return new WebUiElementCollectResponse(items, source, "未识别到可采集元素", false, null);
        }
        WebUiElementAiEnhancer.Result enhanced = aiEnhancer.enhance(items, request, source);
        List<WebUiElementCollectCandidate> enhancedCandidates = finalizeCandidates(page, items, enhanced.candidates());
        return new WebUiElementCollectResponse(
                enhancedCandidates,
                source,
                enhanced.message(),
                enhanced.enhanced(),
                enhanced.fallbackReason()
        );
    }

    private void collectFormControls(Document document, String scope, Map<String, WebUiElementCollectCandidate> candidates) {
        if (!scopeMatches(scope, "FORM")) {
            return;
        }
        for (Element element : document.select("input:not([type=hidden]), textarea, select")) {
            LocatorSuggestion locator = bestLocator(element);
            if (locator == null) {
                continue;
            }
            String name = readableName(
                    labelText(document, element),
                    attr(element, "aria-label"),
                    attr(element, "placeholder"),
                    attr(element, "name"),
                    attr(element, "id"),
                    element.tagName()
            );
            addCandidate(candidates, createCandidate(
                    document,
                    element,
                    "FORM",
                    "表单区",
                    suffixName(name, controlSuffix(element)),
                    locator.type(),
                    locator.value(),
                    locator.confidence(),
                    locator.reason()
            ));
        }
    }

    private void collectButtons(Document document, String scope, Map<String, WebUiElementCollectCandidate> candidates) {
        if (!scopeMatches(scope, "BUTTON")) {
            return;
        }
        for (Element element : document.select("button, input[type=button], input[type=submit], input[type=reset], a[role=button], [role=button]")) {
            LocatorSuggestion locator = buttonLocator(element);
            if (locator == null) {
                continue;
            }
            String name = readableName(
                    attr(element, "aria-label"),
                    attr(element, "value"),
                    element.ownText(),
                    attr(element, "title"),
                    attr(element, "id")
            );
            addCandidate(candidates, createCandidate(
                    document,
                    element,
                    "BUTTON",
                    "操作区",
                    suffixName(name, "按钮"),
                    locator.type(),
                    locator.value(),
                    locator.confidence(),
                    locator.reason()
            ));
        }
    }

    private void collectTables(Document document, String scope, Map<String, WebUiElementCollectCandidate> candidates) {
        if (!scopeMatches(scope, "TABLE")) {
            return;
        }
        for (Element element : document.select("table, .el-table, [role=table], [role=grid]")) {
            LocatorSuggestion locator = bestLocator(element);
            if (locator == null) {
                continue;
            }
            String name = readableName(attr(element, "aria-label"), attr(element, "id"), attr(element, "class"), "结果");
            addCandidate(candidates, createCandidate(
                    document,
                    element,
                    "TABLE",
                    "表格区",
                    suffixName(name, "表格"),
                    locator.type(),
                    locator.value(),
                    Math.max(locator.confidence() - 5, 60),
                    locator.reason()
            ));
        }
    }

    private void collectDialogs(Document document, String scope, Map<String, WebUiElementCollectCandidate> candidates) {
        if (!scopeMatches(scope, "DIALOG")) {
            return;
        }
        for (Element element : document.select("[role=dialog], dialog, .el-dialog, .modal, .ant-modal")) {
            LocatorSuggestion locator = bestLocator(element);
            if (locator == null) {
                continue;
            }
            String name = readableName(attr(element, "aria-label"), attr(element, "id"), firstHeadingText(element), "确认");
            addCandidate(candidates, createCandidate(
                    document,
                    element,
                    "DIALOG",
                    "弹窗区",
                    suffixName(name, "弹窗"),
                    locator.type(),
                    locator.value(),
                    Math.max(locator.confidence() - 8, 55),
                    locator.reason()
            ));
        }
    }

    private LocatorSuggestion buttonLocator(Element element) {
        String text = blankToNull(readableText(element));
        if (text != null) {
            return new LocatorSuggestion("ROLE", "button:" + text, 88, "按钮文本清晰，使用 role 定位可读性较好");
        }
        return bestLocator(element);
    }

    private LocatorSuggestion bestLocator(Element element) {
        String testId = firstAttr(element, "data-testid", "data-test", "data-cy", "data-qa");
        if (testId != null) {
            return new LocatorSuggestion("TEST_ID", testId, 96, "优先使用测试属性，稳定性最高");
        }
        String id = attr(element, "id");
        if (id != null) {
            String locator = CSS_IDENTIFIER.matcher(id).matches() ? "#" + id : "[id=\"" + cssAttributeEscape(id) + "\"]";
            return new LocatorSuggestion("CSS", locator, 92, "优先使用 id，定位稳定");
        }
        String name = attr(element, "name");
        if (name != null) {
            return new LocatorSuggestion("CSS", element.tagName() + "[name=\"" + cssAttributeEscape(name) + "\"]", 86, "使用 name 属性定位，适合表单元素");
        }
        String placeholder = attr(element, "placeholder");
        if (placeholder != null) {
            return new LocatorSuggestion("PLACEHOLDER", placeholder, 82, "使用 placeholder 定位，便于人工阅读");
        }
        String ariaLabel = attr(element, "aria-label");
        if (ariaLabel != null) {
            return new LocatorSuggestion("CSS", element.tagName() + "[aria-label=\"" + cssAttributeEscape(ariaLabel) + "\"]", 80, "使用 aria-label 属性定位");
        }
        String className = firstStableClass(element);
        if (className != null) {
            return new LocatorSuggestion("CSS", element.tagName() + "." + className, 66, "使用 class 作为兜底定位，保存前建议确认唯一性");
        }
        return new LocatorSuggestion("CSS", element.tagName(), 45, "仅识别到标签定位，建议补充 data-testid 或更稳定属性");
    }

    private WebUiElementCollectCandidate createCandidate(
            Document document,
            Element element,
            String elementType,
            String groupName,
            String elementName,
            String locatorType,
            String locatorValue,
            Integer confidence,
            String reason
    ) {
        return new WebUiElementCollectCandidate(
                normalizeStandardGroupName(groupName),
                elementName,
                locatorType,
                locatorValue,
                null,
                null,
                null,
                confidence,
                reason,
                element.tagName(),
                elementType,
                blankToNull(readableText(element)),
                attr(element, "placeholder"),
                attr(element, "aria-label"),
                labelText(document, element),
                nearbyHeadingText(element),
                null,
                confidence == null || confidence >= 60,
                confidence != null && confidence < 60 ? "定位器稳定性较低，建议人工确认后保存" : null,
                maintenanceSuggestion(locatorType, confidence),
                reason,
                "SKIPPED",
                null,
                "离线候选未执行浏览器验证",
                null,
                "RULE",
                null
        );
    }

    private List<WebUiElementCollectCandidate> validateCandidates(Page page, List<WebUiElementCollectCandidate> candidates) {
        if (page == null || locatorSupport == null || candidates.isEmpty()) {
            return candidates;
        }
        return candidates.stream()
                .map(candidate -> validateCandidate(page, candidate))
                .toList();
    }

    private List<WebUiElementCollectCandidate> finalizeCandidates(
            Page page,
            List<WebUiElementCollectCandidate> ruleCandidates,
            List<WebUiElementCollectCandidate> candidates
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        Map<String, WebUiElementCollectCandidate> ruleByLocator = new LinkedHashMap<>();
        for (WebUiElementCollectCandidate ruleCandidate : ruleCandidates) {
            ruleByLocator.put(locatorKey(ruleCandidate.locatorType(), ruleCandidate.locatorValue()), ruleCandidate);
        }
        Map<String, WebUiElementCollectCandidate> deduped = new LinkedHashMap<>();
        for (WebUiElementCollectCandidate candidate : candidates) {
            String key = locatorKey(candidate.locatorType(), candidate.locatorValue());
            if (key == null || deduped.containsKey(key)) {
                continue;
            }
            WebUiElementCollectCandidate normalized = ruleByLocator.containsKey(key)
                    ? withSaveMetadata(candidate, "RULE", candidate.saveBlockedReason(), candidate.recommendedToSave(), candidate.notRecommendedReason())
                    : ensureAiSupplementValidation(page, candidate);
            deduped.put(key, normalized);
        }
        return deduped.values().stream().limit(MAX_CANDIDATES).toList();
    }

    private WebUiElementCollectCandidate ensureAiSupplementValidation(Page page, WebUiElementCollectCandidate candidate) {
        WebUiElementCollectCandidate normalized = withSaveMetadata(candidate, "AI_SUPPLEMENT", candidate.saveBlockedReason(), candidate.recommendedToSave(), candidate.notRecommendedReason());
        if (page != null && locatorSupport != null) {
            normalized = validateCandidate(page, normalized);
        } else if (blankToNull(normalized.validationStatus()) == null || "SKIPPED".equals(normalized.validationStatus())) {
            normalized = copyCandidate(normalized, "AI_UNVERIFIED", null, "AI 补充候选未完成后端验证", normalized.screenshotBase64(), normalized.recommendedToSave(), normalized.notRecommendedReason(), normalized.candidateSource(), normalized.saveBlockedReason());
        }
        if (!"PASSED".equals(normalized.validationStatus())) {
            return blockSave(normalized, "AI 补充候选未完成后端验证，不能保存");
        }
        if (normalized.matchCount() == null || normalized.matchCount() != 1) {
            return blockSave(normalized, "AI 补充候选未唯一匹配，不能保存");
        }
        return normalized;
    }

    private WebUiElementCollectCandidate blockSave(WebUiElementCollectCandidate candidate, String reason) {
        return copyCandidate(candidate, candidate.validationStatus(), candidate.matchCount(), candidate.validationMessage(), candidate.screenshotBase64(), false, candidate.notRecommendedReason() == null ? reason : candidate.notRecommendedReason(), candidate.candidateSource(), reason);
    }

    private WebUiElementCollectCandidate withSaveMetadata(
            WebUiElementCollectCandidate candidate,
            String candidateSource,
            String saveBlockedReason,
            Boolean recommendedToSave,
            String notRecommendedReason
    ) {
        return copyCandidate(candidate, candidate.validationStatus(), candidate.matchCount(), candidate.validationMessage(), candidate.screenshotBase64(), recommendedToSave, notRecommendedReason, candidateSource, saveBlockedReason);
    }

    private WebUiElementCollectCandidate validateCandidate(Page page, WebUiElementCollectCandidate candidate) {
        try {
            Locator locator = locatorSupport.resolve(page, candidate.locatorType(), candidate.locatorValue());
            int count = locator.count();
            byte[] screenshot = null;
            if (count > 0) {
                locator.first().scrollIntoViewIfNeeded();
                screenshot = page.screenshot();
            }
            String status = count == 1 ? "PASSED" : count > 1 ? "MULTIPLE" : "FAILED";
            String message = count == 1
                    ? "定位器验证通过"
                    : count > 1 ? "定位器匹配到多个元素，建议人工确认唯一性" : "未找到匹配元素";
            return withValidation(candidate, status, count, message, screenshot);
        } catch (RuntimeException exception) {
            return withValidation(candidate, "FAILED", 0, readableError(exception), null);
        }
    }

    private WebUiElementCollectCandidate withValidation(
            WebUiElementCollectCandidate candidate,
            String validationStatus,
            Integer matchCount,
            String validationMessage,
            byte[] screenshot
    ) {
        return new WebUiElementCollectCandidate(
                normalizeStandardGroupName(candidate.groupName()),
                candidate.elementName(),
                candidate.locatorType(),
                candidate.locatorValue(),
                candidate.framePath(),
                candidate.shadowPath(),
                candidate.locatorCandidates(),
                candidate.confidence(),
                candidate.reason(),
                candidate.tagName(),
                candidate.elementType(),
                candidate.text(),
                candidate.placeholder(),
                candidate.ariaLabel(),
                candidate.labelText(),
                candidate.nearbyHeading(),
                candidate.businessMeaning(),
                candidate.recommendedToSave(),
                candidate.notRecommendedReason(),
                candidate.maintenanceSuggestion(),
                candidate.stabilityNote(),
                validationStatus,
                matchCount,
                validationMessage,
                screenshot == null ? null : Base64.getEncoder().encodeToString(screenshot),
                blankToNull(candidate.candidateSource()) == null ? "RULE" : candidate.candidateSource(),
                candidate.saveBlockedReason()
        );
    }

    WebUiElementCollectCandidate copyCandidate(
            WebUiElementCollectCandidate candidate,
            String validationStatus,
            Integer matchCount,
            String validationMessage,
            String screenshotBase64,
            Boolean recommendedToSave,
            String notRecommendedReason,
            String candidateSource,
            String saveBlockedReason
    ) {
        return new WebUiElementCollectCandidate(
                normalizeStandardGroupName(candidate.groupName()),
                candidate.elementName(),
                candidate.locatorType(),
                candidate.locatorValue(),
                candidate.framePath(),
                candidate.shadowPath(),
                candidate.locatorCandidates(),
                candidate.confidence(),
                candidate.reason(),
                candidate.tagName(),
                candidate.elementType(),
                candidate.text(),
                candidate.placeholder(),
                candidate.ariaLabel(),
                candidate.labelText(),
                candidate.nearbyHeading(),
                candidate.businessMeaning(),
                recommendedToSave,
                notRecommendedReason,
                candidate.maintenanceSuggestion(),
                candidate.stabilityNote(),
                validationStatus,
                matchCount,
                validationMessage,
                screenshotBase64,
                blankToNull(candidateSource) == null ? "RULE" : candidateSource,
                saveBlockedReason
        );
    }

    private void addCandidate(Map<String, WebUiElementCollectCandidate> candidates, WebUiElementCollectCandidate candidate) {
        if (blankToNull(candidate.elementName()) == null || blankToNull(candidate.locatorValue()) == null) {
            return;
        }
        String key = candidate.locatorType() + "::" + candidate.locatorValue();
        candidates.putIfAbsent(key, candidate);
    }

    String locatorKey(String locatorType, String locatorValue) {
        String normalizedType = blankToNull(locatorType);
        String normalizedValue = blankToNull(locatorValue);
        if (normalizedType == null || normalizedValue == null) {
            return null;
        }
        return normalizedType.toUpperCase(Locale.ROOT) + "::" + normalizedValue;
    }

    String labelText(Document document, Element element) {
        String id = attr(element, "id");
        if (id != null) {
            Element label = document.selectFirst("label[for=\"" + cssAttributeEscape(id) + "\"]");
            if (label != null) {
                return label.text();
            }
        }
        Element parent = element.parent();
        if (parent != null && "label".equalsIgnoreCase(parent.tagName())) {
            return parent.text();
        }
        return null;
    }

    private String firstHeadingText(Element element) {
        Element heading = element.selectFirst("h1, h2, h3, h4, .el-dialog__title, .modal-title");
        return heading == null ? null : heading.text();
    }

    private String nearbyHeadingText(Element element) {
        Element current = element;
        while (current != null) {
            Element previousHeading = current.previousElementSibling();
            while (previousHeading != null) {
                if (previousHeading.is("h1, h2, h3, h4, .el-dialog__title, .modal-title")) {
                    return blankToNull(previousHeading.text());
                }
                previousHeading = previousHeading.previousElementSibling();
            }
            Element parent = current.parent();
            if (parent != null) {
                String heading = firstHeadingText(parent);
                if (blankToNull(heading) != null) {
                    return heading;
                }
            }
            current = parent;
        }
        return null;
    }

    String maintenanceSuggestion(String locatorType, Integer confidence) {
        if ("TEST_ID".equalsIgnoreCase(locatorType)) {
            return "优先保留测试属性，适合长期维护";
        }
        if (confidence != null && confidence >= 85) {
            return "当前定位器较稳定，建议保存前确认页面唯一性";
        }
        return "建议研发补充 data-testid，或人工优化为更唯一的定位器";
    }

    private String firstAttr(Element element, String... names) {
        for (String name : names) {
            String value = attr(element, name);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String attr(Element element, String name) {
        return blankToNull(element.attr(name));
    }

    private String readableText(Element element) {
        String text = element.ownText();
        if (blankToNull(text) != null) {
            return text.trim();
        }
        return element.text();
    }

    private String readableName(String... values) {
        for (String value : values) {
            String normalized = blankToNull(value);
            if (normalized != null) {
                return cleanupName(normalized);
            }
        }
        return "未命名";
    }

    private String cleanupName(String value) {
        String normalized = value.replaceAll("\\s+", "");
        normalized = normalized.replace("请输入", "").replace("请填写", "").replace("请选择", "");
        normalized = normalized.replaceAll("[#._-]+", "");
        return normalized.isBlank() ? "未命名" : normalized;
    }

    private String suffixName(String name, String suffix) {
        if (name.endsWith(suffix)) {
            return name;
        }
        return name + suffix;
    }

    private String controlSuffix(Element element) {
        String tagName = element.tagName().toLowerCase(Locale.ROOT);
        if ("select".equals(tagName)) {
            return "下拉框";
        }
        if ("textarea".equals(tagName)) {
            return "文本域";
        }
        return "输入框";
    }

    private String firstStableClass(Element element) {
        List<String> classes = new ArrayList<>(element.classNames());
        return classes.stream()
                .filter(value -> !value.startsWith("is-"))
                .filter(value -> !value.startsWith("has-"))
                .filter(value -> !value.matches(".*\\d{3,}.*"))
                .filter(value -> CSS_IDENTIFIER.matcher(value).matches())
                .findFirst()
                .orElse(null);
    }

    private boolean scopeMatches(String scope, String target) {
        return "ALL".equals(scope) || target.equals(scope);
    }

    String normalizeScope(String scope) {
        String normalized = blankToNull(scope);
        if (normalized == null) {
            return "ALL";
        }
        return normalized.toUpperCase(Locale.ROOT);
    }

    private String cssAttributeEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    String readableError(RuntimeException exception) {
        String message = blankToNull(exception.getMessage());
        if (message == null) {
            return "浏览器无法打开页面";
        }
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    BrowserType browserType(Playwright playwright, String browserType) {
        return switch (normalizeBrowserType(browserType)) {
            case "FIREFOX" -> playwright.firefox();
            case "WEBKIT" -> playwright.webkit();
            default -> playwright.chromium();
        };
    }

    private record LocatorSuggestion(String type, String value, int confidence, String reason) {
    }
    String normalizeStandardGroupName(String value) {
        String normalized = blankToNull(value);
        if (normalized == null) {
            return "未分类";
        }
        if ("顶部导航区".equals(normalized)
                || "筛选表单区".equals(normalized)
                || "操作按钮区".equals(normalized)
                || "数据表格区".equals(normalized)
                || "弹窗区".equals(normalized)
                || "侧边栏区".equals(normalized)
                || "未分类".equals(normalized)) {
            return normalized;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.matches(".*(顶部|导航|菜单|页头|header|nav|menu).*")) {
            return "顶部导航区";
        }
        if (lower.matches(".*(筛选|查询|搜索|检索|过滤|表单|输入|选择|filter|search|form).*")) {
            return "筛选表单区";
        }
        if (lower.matches(".*(操作|按钮|工具栏|新增|添加|编辑|删除|提交|保存|确定|取消|关闭|批量|action|button|toolbar).*")) {
            return "操作按钮区";
        }
        if (lower.matches(".*(表格|列表|清单|数据|table|list|grid).*")) {
            return "数据表格区";
        }
        if (lower.matches(".*(弹窗|抽屉|浮层|对话框|modal|dialog|drawer|popup).*")) {
            return "弹窗区";
        }
        if (lower.matches(".*(侧边|侧栏|边栏|aside|sidebar).*")) {
            return "侧边栏区";
        }
        return "未分类";
    }
}

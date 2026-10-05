package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJob;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJobResult;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BossJobCrawlerService {

    private static final String SOURCE = "Boss直聘";
    private static final String WEB_SOURCE = "网页搜索";
    private static final String SEARCH_ENTRY_SOURCE = "岗位搜索入口";
    private static final String BASE_URL = "https://www.zhipin.com";
    private static final String MOBILE_BASE_URL = "https://m.zhipin.com";
    private static final List<String> KNOWN_JOB_SITE_MARKERS = List.of(
            "zhipin.com", "liepin.com", "51job.com", "zhaopin.com", "lagou.com",
            "jobui.com", "kanzhun.com", "yingjiesheng.com", "nowcoder.com", "maimai.cn",
            "jobs.bytedance.com", "job.toutiao.com", "careers.tencent.com", "jobs.alibaba.com",
            "mokahr.com", "moseeker.com", "jobs.", "career.", "careers.", "campus."
    );
    private static final Pattern JOB_LINK_PATTERN = Pattern.compile(
            "href=[\"'](?<href>(?:https?:)?//www\\.zhipin\\.com/job_detail/[^\"']+|/job_detail/[^\"']+)[\"']",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern GENERIC_LINK_PATTERN = Pattern.compile(
            "<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );
    private static final Pattern MARKDOWN_LINK_PATTERN = Pattern.compile(
            "\\[([^\\]]{1,180})\\]\\((https?://[^\\s)]+)\\)",
            Pattern.CASE_INSENSITIVE
    );

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String cityCode;
    private final boolean jinaEnabled;
    private final String jinaApiKey;
    private final int searchTimeoutSeconds;

    record SearchCandidate(String title, String snippet, String url) {
    }

    @Autowired
    public BossJobCrawlerService(
            @Value("${resumemate.jobs.boss.enabled:true}") boolean enabled,
            @Value("${resumemate.jobs.boss.city-code:100010000}") String cityCode,
            @Value("${resumemate.jobs.jina.enabled:true}") boolean jinaEnabled,
            @Value("${resumemate.jobs.jina.api-key:${JINA_API_KEY:}}") String jinaApiKey,
            @Value("${resumemate.jobs.search-timeout-seconds:45}") int searchTimeoutSeconds
    ) {
        this.enabled = enabled;
        this.cityCode = clean(cityCode).isBlank() ? "100010000" : clean(cityCode);
        this.jinaEnabled = jinaEnabled;
        this.jinaApiKey = clean(jinaApiKey);
        this.searchTimeoutSeconds = Math.max(5, Math.min(searchTimeoutSeconds, 60));
        this.objectMapper = new ObjectMapper();
        CookieManager cookieManager = new CookieManager();
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(12))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .cookieHandler(cookieManager);
        proxySelectorFromEnvironment().ifPresent(builder::proxy);
        this.httpClient = builder.build();
    }

    BossJobCrawlerService(boolean enabled, String cityCode) {
        this(enabled, cityCode, true, "");
    }

    public BossJobCrawlerService(boolean enabled, String cityCode, boolean jinaEnabled, String jinaApiKey) {
        this(enabled, cityCode, jinaEnabled, jinaApiKey, 45);
    }

    record SearchBudget(long deadlineNanos, LongSupplier nanoTime) {
        static SearchBudget start(int seconds) {
            return new SearchBudget(System.nanoTime() + Duration.ofSeconds(seconds).toNanos(), System::nanoTime);
        }

        boolean expired() {
            return deadlineNanos - nanoTime.getAsLong() <= 0;
        }

        Duration requestTimeout(int maxSeconds) throws HttpTimeoutException {
            long remaining = deadlineNanos - nanoTime.getAsLong();
            if (remaining <= 0) throw new HttpTimeoutException("Job search time budget exhausted");
            return Duration.ofNanos(Math.min(remaining, Duration.ofSeconds(maxSeconds).toNanos()));
        }
    }

    public RelatedJobResult findRelatedJobs(String keyword, int limit) {
        return findRelatedJobs(keyword, limit, SearchBudget.start(searchTimeoutSeconds));
    }

    RelatedJobResult findRelatedJobs(String keyword, int limit, SearchBudget budget) {
        String resolvedKeyword = choose(clean(keyword), "软件开发工程师");
        String searchUrl = searchUrl(resolvedKeyword);
        if (!enabled) {
            return fallback(resolvedKeyword, searchUrl, "岗位抓取服务已关闭，已提供 Boss 直聘搜索入口。");
        }
        try {
            primeSession(searchUrl, budget);
            List<RelatedJob> apiJobs = safeFetchProvider(() -> fetchPcApiJobs(resolvedKeyword, searchUrl, limit, budget));
            if (!apiJobs.isEmpty()) {
                return new RelatedJobResult(SOURCE, resolvedKeyword, searchUrl, "已从 Boss 直聘岗位接口读取到相关岗位。", apiJobs);
            }
            List<RelatedJob> mobileJobs = safeFetchProvider(() -> fetchMobileApiJobs(resolvedKeyword, limit, budget));
            if (!mobileJobs.isEmpty()) {
                return new RelatedJobResult(SOURCE, resolvedKeyword, searchUrl, "已从 Boss 直聘移动端岗位接口读取到相关岗位。", mobileJobs);
            }
            String webSearchUrl = webSearchUrl(resolvedKeyword);
            List<RelatedJob> webJobs = fetchWebSearchJobs(resolvedKeyword, limit, budget);
            if (!webJobs.isEmpty()) {
                return new RelatedJobResult(WEB_SOURCE, resolvedKeyword, webSearchUrl, "Boss 直聘未返回岗位，已改用公开网页搜索聚合岗位链接。", webJobs);
            }

            HttpResponse<String> response = httpClient.send(
                    htmlRequest(searchUrl, BASE_URL + "/", budget),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );
            if (!isSuccess(response.statusCode())) {
                return fallback(resolvedKeyword, searchUrl, "Boss 直聘返回 HTTP " + response.statusCode() + "，已提供搜索入口。");
            }
            String html = response.body();
            if (isSecurityPage(html)) {
                return fallback(resolvedKeyword, searchUrl, "Boss 直聘返回了安全校验页面，已提供搜索入口。");
            }
            List<RelatedJob> jobs = parseJobs(html, limit);
            if (jobs.isEmpty()) {
                return fallback(resolvedKeyword, searchUrl, "Boss 直聘公开接口和页面都未返回可解析岗位，可能触发安全校验或需要登录。");
            }
            return new RelatedJobResult(SOURCE, resolvedKeyword, searchUrl, "已从 Boss 直聘公开搜索页读取到相关岗位。", jobs);
        } catch (IOException | InterruptedException | IllegalArgumentException error) {
            if (error instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return fallback(resolvedKeyword, searchUrl, "岗位抓取失败：" + safeErrorMessage(error) + "。已提供 Boss 直聘搜索入口。");
        }
    }

    private void primeSession(String searchUrl, SearchBudget budget) {
        try {
            HttpRequest request = HttpRequest.newBuilder(htmlRequest(searchUrl, BASE_URL + "/", budget), (name, value) -> true)
                    .timeout(budget.requestTimeout(3)).build();
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (IOException | InterruptedException ignored) {
            if (ignored instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private List<RelatedJob> fetchPcApiJobs(String keyword, String referer, int limit, SearchBudget budget) throws IOException, InterruptedException {
        String url = BASE_URL + "/wapi/zpgeek/search/joblist.json?scene=1&query="
                + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                + "&city=" + cityCode
                + "&page=1&pageSize=" + Math.max(1, Math.min(limit, 30));
        HttpResponse<String> response = httpClient.send(
                jsonRequest(url, referer, desktopUserAgent(), budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        return parseApiResponse(response, limit);
    }

    private List<RelatedJob> fetchMobileApiJobs(String keyword, int limit, SearchBudget budget) throws IOException, InterruptedException {
        String url = MOBILE_BASE_URL + "/wapi/zpgeek/mobile/search/joblist.json?query="
                + URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                + "&city=" + cityCode
                + "&page=1";
        HttpResponse<String> response = httpClient.send(
                jsonRequest(url, MOBILE_BASE_URL + "/", mobileUserAgent(), budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        return parseApiResponse(response, limit);
    }

    private List<RelatedJob> fetchWebSearchJobs(String keyword, int limit, SearchBudget budget) throws IOException, InterruptedException {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        for (String query : webSearchQueries(keyword)) {
            if (jobs.size() >= resolvedLimit || budget.expired()) {
                break;
            }
            addUniqueJobs(jobs, seenUrls, safeFetchProvider(() -> fetchJinaReaderJobs(query, resolvedLimit - jobs.size(), budget)), resolvedLimit);
            if (jobs.size() >= resolvedLimit || budget.expired()) {
                break;
            }
            addUniqueJobs(jobs, seenUrls, safeFetchProvider(() -> fetchJinaSearchJobs(query, resolvedLimit - jobs.size(), budget)), resolvedLimit);
            if (jobs.size() >= resolvedLimit || budget.expired()) {
                break;
            }
            addUniqueJobs(jobs, seenUrls, safeFetchProvider(() -> fetchBingJobs(query, resolvedLimit - jobs.size(), budget)), resolvedLimit);
            if (jobs.size() >= resolvedLimit || budget.expired()) {
                break;
            }
            addUniqueJobs(jobs, seenUrls, safeFetchProvider(() -> fetchDuckDuckGoJobs(query, resolvedLimit - jobs.size(), budget)), resolvedLimit);
        }
        return List.copyOf(jobs);
    }

    private List<RelatedJob> safeFetchProvider(JobProvider provider) throws InterruptedException {
        try {
            return provider.fetch();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw error;
        } catch (IOException | IllegalArgumentException error) {
            return List.of();
        }
    }

    @FunctionalInterface
    private interface JobProvider {
        List<RelatedJob> fetch() throws IOException, InterruptedException;
    }

    private List<RelatedJob> fetchJinaReaderJobs(String query, int limit, SearchBudget budget) throws IOException, InterruptedException {
        if (!jinaEnabled) {
            return List.of();
        }
        String url = jinaReaderDuckDuckGoUrl(query);
        HttpResponse<String> response = httpClient.send(
                textRequest(url, "https://r.jina.ai/", budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (!isSuccess(response.statusCode())) {
            return List.of();
        }
        return parseJinaResults(response.body(), limit);
    }

    private List<RelatedJob> fetchJinaSearchJobs(String query, int limit, SearchBudget budget) throws IOException, InterruptedException {
        if (!jinaEnabled) {
            return List.of();
        }
        String url = "https://s.jina.ai/" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpResponse<String> response = httpClient.send(
                textRequest(url, "https://s.jina.ai/", budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (!isSuccess(response.statusCode())) {
            return List.of();
        }
        return parseJinaResults(response.body(), limit);
    }

    String jinaReaderDuckDuckGoUrl(String query) {
        return "https://r.jina.ai/http://html.duckduckgo.com/html/?q="
                + URLEncoder.encode(query, StandardCharsets.UTF_8);
    }

    private List<RelatedJob> fetchBingJobs(String query, int limit, SearchBudget budget) throws IOException, InterruptedException {
        String url = "https://www.bing.com/search?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpResponse<String> response = httpClient.send(
                htmlRequest(url, "https://www.bing.com/", budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (!isSuccess(response.statusCode())) {
            return List.of();
        }
        return jobsFromSearchCandidates(parseBingCandidates(response.body()), limit, budget);
    }

    private List<RelatedJob> fetchDuckDuckGoJobs(String query, int limit, SearchBudget budget) throws IOException, InterruptedException {
        String url = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpResponse<String> response = httpClient.send(
                htmlRequest(url, "https://duckduckgo.com/", budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (!isSuccess(response.statusCode())) {
            return List.of();
        }
        return jobsFromSearchCandidates(parseDuckDuckGoCandidates(response.body()), limit, budget);
    }

    List<RelatedJob> parseBingResults(String html, int limit) {
        return directJobsFromSearchCandidates(parseBingCandidates(html), limit);
    }

    List<SearchCandidate> parseBingCandidates(String html) {
        List<SearchCandidate> candidates = new ArrayList<>();
        Matcher matcher = Pattern.compile("<li[^>]*class=[\"'][^\"']*b_algo[^\"']*[\"'][\\s\\S]*?<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>([\\s\\S]*?)(?=<li[^>]*class=[\"'][^\"']*b_algo|</ol>|$)", Pattern.CASE_INSENSITIVE)
                .matcher(safeHtml(html));
        while (matcher.find()) {
            String url = normalizeSearchUrl(matcher.group(1));
            String title = htmlText(matcher.group(2));
            String snippet = htmlText(matcher.group(3));
            if (hasText(title) && hasText(url)) {
                candidates.add(new SearchCandidate(title, snippet, url));
            }
        }
        return List.copyOf(candidates);
    }

    List<RelatedJob> parseDuckDuckGoResults(String html, int limit) {
        return directJobsFromSearchCandidates(parseDuckDuckGoCandidates(html), limit);
    }

    List<SearchCandidate> parseDuckDuckGoCandidates(String html) {
        List<SearchCandidate> candidates = new ArrayList<>();
        Matcher matcher = Pattern.compile("<a[^>]+class=[\"'][^\"']*result__a[^\"']*[\"'][^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>([\\s\\S]*?)(?=<a[^>]+class=[\"'][^\"']*result__a|$)", Pattern.CASE_INSENSITIVE)
                .matcher(safeHtml(html));
        while (matcher.find()) {
            String url = normalizeSearchUrl(matcher.group(1));
            String title = htmlText(matcher.group(2));
            String snippet = htmlText(matcher.group(3));
            if (hasText(title) && hasText(url)) {
                candidates.add(new SearchCandidate(title, snippet, url));
            }
        }
        return List.copyOf(candidates);
    }

    List<RelatedJob> parseJinaResults(String markdown, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        Matcher matcher = Pattern.compile("(?ms)(?:^|\\R)Title:\\s*(.*?)\\RURL Source:\\s*(https?://\\S+)(.*?)(?=\\RTitle:\\s|\\z)")
                .matcher(safeHtml(markdown));
        while (matcher.find() && jobs.size() < resolvedLimit) {
            String title = cleanMarkdownText(matcher.group(1));
            String url = normalizeSearchUrl(matcher.group(2));
            String content = matcher.group(3);
            String snippet = cleanMarkdownText(content);
            RelatedJob directJob = searchResultToJob(title, snippet, url);
            if (directJob != null) {
                addUniqueJobs(jobs, seenUrls, List.of(directJob), resolvedLimit);
            }
            addUniqueJobs(jobs, seenUrls, parseMarkdownJobLinks(content, url, title, snippet, resolvedLimit - jobs.size()), resolvedLimit);
        }
        if (jobs.isEmpty()) {
            addUniqueJobs(jobs, seenUrls, parseMarkdownJobLinks(safeHtml(markdown), "", "", cleanMarkdownText(markdown), resolvedLimit), resolvedLimit);
        }
        return List.copyOf(jobs);
    }

    private List<RelatedJob> parseMarkdownJobLinks(String markdown, String pageUrl, String pageTitle, String pageSnippet, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        Matcher matcher = MARKDOWN_LINK_PATTERN.matcher(safeHtml(markdown));
        while (matcher.find() && jobs.size() < resolvedLimit) {
            String title = cleanMarkdownText(matcher.group(1));
            String url = clean(matcher.group(2));
            if (hasText(pageUrl)) {
                url = normalizeUrlAgainst(pageUrl, url);
            }
            url = normalizeSearchUrl(url);
            if (!hasText(url) || !seenUrls.add(url)) {
                continue;
            }
            String block = surroundingTextBlock(safeHtml(markdown), matcher.start(), matcher.end());
            String snippet = cleanMarkdownText(block + " " + pageSnippet);
            if (!isSpecificJobUrl(title, snippet, url)) {
                continue;
            }
            String resolvedTitle = landingJobTitle(title, pageTitle, block);
            RelatedJob job = searchResultToJob(resolvedTitle, snippet, url);
            if (job != null) {
                jobs.add(job);
            }
        }
        return List.copyOf(jobs);
    }

    private List<RelatedJob> parseApiResponse(HttpResponse<String> response, int limit) throws IOException {
        if (!isSuccess(response.statusCode())) {
            return List.of();
        }
        return parseApiBody(response.body(), limit);
    }

    List<RelatedJob> parseApiBody(String body, int limit) throws IOException {
        if (!hasText(body) || isSecurityPage(body) || !body.trim().startsWith("{")) {
            return List.of();
        }
        JsonNode root = objectMapper.readTree(body);
        JsonNode jobList = findArray(root, List.of("jobList", "jobs", "geekJobs", "jobCards"));
        if (jobList != null && jobList.isArray()) {
            List<RelatedJob> jobs = parseJsonJobs(jobList, limit);
            if (!jobs.isEmpty()) {
                return jobs;
            }
        }
        JsonNode html = findTextNode(root, List.of("html", "jobHtml", "listHtml"));
        if (html != null && hasText(html.asText())) {
            return parseJobs(html.asText(), limit);
        }
        return List.of();
    }

    private List<RelatedJob> parseJsonJobs(JsonNode jobList, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, 30));
        List<RelatedJob> jobs = new ArrayList<>();
        for (JsonNode item : jobList) {
            if (jobs.size() >= resolvedLimit) {
                break;
            }
            String title = firstText(item, "jobName", "jobTitle", "positionName", "title");
            String company = firstText(item, "brandName", "companyName", "company", "companyFullName");
            String salary = firstText(item, "salaryDesc", "salary", "salaryName");
            String city = firstText(item, "cityName", "city", "workCity");
            String area = firstText(item, "areaDistrict", "districtName", "businessDistrict");
            String location = joinDistinct(" · ", city, area);
            String experience = firstText(item, "jobExperience", "experienceName", "experience");
            String education = firstText(item, "jobDegree", "degreeName", "degree");
            List<String> tags = jsonTags(item);
            String url = jobDetailUrl(item);
            if (!hasText(title) && !hasText(company)) {
                continue;
            }
            jobs.add(new RelatedJob(
                    compact(title, 80),
                    compact(company, 80),
                    compact(salary, 40),
                    compact(location, 60),
                    compact(experience, 40),
                    compact(education, 40),
                    tags.stream().limit(8).toList(),
                    SOURCE,
                    url
            ));
        }
        return List.copyOf(jobs);
    }

    List<RelatedJob> parseJobs(String html, int limit) {
        if (html == null || html.isBlank()) {
            return List.of();
        }
        int resolvedLimit = Math.max(1, Math.min(limit, 30));
        Matcher matcher = JOB_LINK_PATTERN.matcher(html);
        Set<String> seenUrls = new LinkedHashSet<>();
        List<RelatedJob> jobs = new ArrayList<>();
        while (matcher.find() && jobs.size() < resolvedLimit) {
            String url = normalizeUrl(matcher.group("href"));
            if (!seenUrls.add(url)) {
                continue;
            }
            String block = surroundingBlock(html, matcher.start(), matcher.end());
            RelatedJob job = parseJobBlock(block, url);
            if (hasText(job.title()) || hasText(job.company())) {
                jobs.add(job);
            }
        }
        return List.copyOf(jobs);
    }

    private RelatedJob parseJobBlock(String block, String url) {
        String text = htmlText(block);
        String title = firstText(block,
                "job-name",
                "job-title",
                "job-info",
                "name"
        );
        String company = firstText(block,
                "company-name",
                "company-text",
                "company-info",
                "boss-name"
        );
        String salary = firstText(block,
                "salary",
                "red",
                "job-salary"
        );
        String location = firstText(block,
                "job-area",
                "job-location",
                "location"
        );
        if (!hasText(title)) {
            title = firstUsefulSegment(text, List.of(company, salary, location));
        }
        if (!hasText(company)) {
            company = findAfter(text, title, salary, location);
        }
        List<String> tags = extractTags(block);
        return new RelatedJob(
                compact(title, 80),
                compact(company, 80),
                compact(salary, 40),
                compact(location, 40),
                firstMatched(tags, List.of("经验", "年", "不限", "应届")),
                firstMatched(tags, List.of("学历", "本科", "大专", "硕士", "博士", "不限")),
                tags.stream().limit(8).toList(),
                SOURCE,
                url
        );
    }

    private List<String> extractTags(String block) {
        List<String> tags = new ArrayList<>();
        Matcher matcher = Pattern.compile("<(?:li|span)[^>]*(?:tag|job-card-footer|job-tag)[^>]*>(.*?)</(?:li|span)>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL)
                .matcher(block);
        while (matcher.find() && tags.size() < 12) {
            String tag = htmlText(matcher.group(1));
            if (hasText(tag) && tags.stream().noneMatch(tag::equals)) {
                tags.add(tag);
            }
        }
        if (tags.isEmpty()) {
            for (String segment : htmlText(block).split("\\s+")) {
                if (segment.length() <= 24 && containsAny(segment, List.of("Java", "Vue", "React", "Spring", "MySQL", "Redis", "本科", "经验", "年", "不限"))) {
                    tags.add(segment);
                }
                if (tags.size() >= 8) {
                    break;
                }
            }
        }
        return List.copyOf(tags);
    }

    private String firstText(String block, String... classKeywords) {
        for (String keyword : classKeywords) {
            Pattern pattern = Pattern.compile("<[^>]*class=[\"'][^\"']*" + Pattern.quote(keyword) + "[^\"']*[\"'][^>]*>(.*?)</[^>]+>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
            Matcher matcher = pattern.matcher(block);
            if (matcher.find()) {
                String value = htmlText(matcher.group(1));
                if (hasText(value)) {
                    return value;
                }
            }
        }
        return "";
    }

    private String surroundingBlock(String html, int from, int to) {
        int start = Math.max(0, from - 1800);
        int end = Math.min(html.length(), to + 2200);
        int cardStart = Math.max(html.lastIndexOf("<li", from), html.lastIndexOf("<div", from));
        if (cardStart >= 0 && from - cardStart < 1800) {
            start = cardStart;
        }
        int cardEnd = html.indexOf("</li>", to);
        if (cardEnd >= 0 && cardEnd - to < 2200) {
            end = cardEnd + 5;
        }
        return html.substring(start, end);
    }

    private String surroundingTextBlock(String text, int from, int to) {
        String source = safeHtml(text);
        int start = Math.max(0, from - 1200);
        int end = Math.min(source.length(), to + 1600);
        return source.substring(start, end);
    }

    private String htmlText(String html) {
        return decodeEntities(html == null ? "" : html)
                .replaceAll("<script[\\s\\S]*?</script>", " ")
                .replaceAll("<style[\\s\\S]*?</style>", " ")
                .replaceAll("<[^>]+>", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String cleanMarkdownText(String markdown) {
        return decodeEntities(markdown == null ? "" : markdown)
                .replaceAll("(?m)^#+\\s*", "")
                .replaceAll("!\\[[^\\]]*]\\([^)]*\\)", " ")
                .replaceAll("\\[([^\\]]+)]\\([^)]*\\)", "$1")
                .replaceAll("[*_`>]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String decodeEntities(String value) {
        return value
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
    }

    private String firstUsefulSegment(String text, List<String> ignored) {
        for (String segment : text.split("\\s+")) {
            String value = clean(segment);
            if (!hasText(value) || value.length() > 50) {
                continue;
            }
            if (value.endsWith(":") || "markdown".equalsIgnoreCase(value) || "content".equalsIgnoreCase(value)) {
                continue;
            }
            boolean skip = ignored.stream().filter(this::hasText).anyMatch(value::equals);
            if (!skip) {
                return value;
            }
        }
        return "";
    }

    private String findAfter(String text, String... anchors) {
        String source = clean(text);
        for (String anchor : anchors) {
            if (!hasText(anchor)) {
                continue;
            }
            int index = source.indexOf(anchor);
            if (index < 0) {
                continue;
            }
            String tail = source.substring(Math.min(source.length(), index + anchor.length())).trim();
            String value = firstUsefulSegment(tail, List.of(anchor));
            if (hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String firstMatched(List<String> tags, List<String> markers) {
        return tags.stream()
                .filter(tag -> containsAny(tag, markers))
                .findFirst()
                .orElse("");
    }

    private List<String> webSearchQueries(String keyword) {
        String value = choose(keyword, "软件开发工程师");
        String quoted = "\"" + value + "\"";
        return List.of(
                value + " 招聘 岗位 site:zhipin.com/job_detail",
                quoted + " 招聘 岗位 site:zhipin.com/job_detail",
                value + " 招聘 岗位 site:liepin.com/job",
                quoted + " 招聘 岗位 site:liepin.com/job",
                value + " 招聘 职位 site:jobs.51job.com",
                quoted + " 招聘 职位 site:jobs.51job.com",
                value + " 招聘 职位 site:zhaopin.com",
                quoted + " 招聘 职位 site:zhaopin.com",
                quoted + " 社招 site:jobs.bytedance.com/referral/pc/position",
                quoted + " 社招 site:careers.tencent.com/jobdesc.html",
                quoted + " 招聘 site:jobs.alibaba.com",
                quoted + " 招聘 site:nowcoder.com/jobs",
                value + " 招聘 岗位 职位",
                value + " 企业招聘 社招"
        );
    }

    private void addUniqueJobs(List<RelatedJob> target, Set<String> seenUrls, List<RelatedJob> values, int limit) {
        for (RelatedJob job : values) {
            if (target.size() >= limit) {
                break;
            }
            String url = clean(job.url());
            if (hasText(url) && seenUrls.add(url)) {
                target.add(job);
            }
        }
    }

    private List<RelatedJob> jobsFromSearchCandidates(List<SearchCandidate> candidates, int limit, SearchBudget budget) throws IOException, InterruptedException {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        int landingAttempts = 0;
        for (SearchCandidate candidate : candidates) {
            if (jobs.size() >= resolvedLimit) {
                break;
            }
            RelatedJob directJob = searchResultToJob(candidate.title(), candidate.snippet(), candidate.url());
            if (directJob != null) {
                addUniqueJobs(jobs, seenUrls, List.of(directJob), resolvedLimit);
                continue;
            }
            if (budget.expired() || landingAttempts >= 4 || !isLikelyJobLandingPage(candidate.title(), candidate.snippet(), candidate.url())) {
                continue;
            }
            landingAttempts++;
            try {
                List<RelatedJob> landingJobs = fetchJobsFromLandingPage(candidate, resolvedLimit - jobs.size(), budget);
                addUniqueJobs(jobs, seenUrls, landingJobs, resolvedLimit);
            } catch (IOException | IllegalArgumentException ignored) {
                // A single blocked search result page should not fail the whole aggregation.
            }
        }
        return List.copyOf(jobs);
    }

    private List<RelatedJob> directJobsFromSearchCandidates(List<SearchCandidate> candidates, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        for (SearchCandidate candidate : candidates) {
            if (jobs.size() >= resolvedLimit) {
                break;
            }
            RelatedJob job = searchResultToJob(candidate.title(), candidate.snippet(), candidate.url());
            if (job != null) {
                addUniqueJobs(jobs, seenUrls, List.of(job), resolvedLimit);
            }
        }
        return List.copyOf(jobs);
    }

    private List<RelatedJob> fetchJobsFromLandingPage(SearchCandidate candidate, int limit, SearchBudget budget) throws IOException, InterruptedException {
        HttpResponse<String> response = httpClient.send(
                htmlRequest(candidate.url(), choose(originOf(candidate.url()), "https://www.bing.com/"), budget),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );
        if (!isSuccess(response.statusCode()) || isSecurityPage(response.body())) {
            return List.of();
        }
        return parseLandingPageJobs(response.body(), candidate, limit);
    }

    List<RelatedJob> parseLandingPageJobs(String html, String pageUrl, String title, String snippet, int limit) {
        return parseLandingPageJobs(html, new SearchCandidate(title, snippet, pageUrl), limit);
    }

    private List<RelatedJob> parseLandingPageJobs(String html, SearchCandidate candidate, int limit) {
        int resolvedLimit = Math.max(1, Math.min(limit, 20));
        List<RelatedJob> jobs = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();
        Matcher matcher = GENERIC_LINK_PATTERN.matcher(safeHtml(html));
        while (matcher.find() && jobs.size() < resolvedLimit) {
            String url = normalizeUrlAgainst(candidate.url(), matcher.group(1));
            if (!hasText(url) || !seenUrls.add(url)) {
                continue;
            }
            String anchorText = htmlText(matcher.group(2));
            String block = surroundingBlock(safeHtml(html), matcher.start(), matcher.end());
            String snippet = clean(htmlText(block) + " " + candidate.snippet());
            if (!isSpecificJobUrl(anchorText, snippet, url)) {
                continue;
            }
            String title = landingJobTitle(anchorText, candidate.title(), block);
            RelatedJob job = searchResultToJob(title, snippet, url);
            if (job != null) {
                jobs.add(job);
            }
        }
        return List.copyOf(jobs);
    }

    private RelatedJob searchResultToJob(String title, String snippet, String url) {
        String resolvedUrl = clean(url);
        if (!isLikelyJobResult(title, snippet, resolvedUrl)) {
            return null;
        }
        String text = clean(title + " " + snippet);
        String company = companyFromTitle(title);
        if (!hasText(company)) {
            company = hostLabel(resolvedUrl);
        }
        List<String> tags = extractSearchTags(text, resolvedUrl);
        return new RelatedJob(
                compact(cleanTitle(title), 90),
                compact(company, 80),
                extractSalary(text),
                extractLocation(text),
                firstMatched(tags, List.of("经验", "年", "不限", "应届")),
                firstMatched(tags, List.of("本科", "大专", "硕士", "博士", "学历", "不限")),
                tags.stream().limit(8).toList(),
                WEB_SOURCE,
                resolvedUrl
        );
    }

    private boolean isLikelyJobLandingPage(String title, String snippet, String url) {
        String lowerUrl = clean(url).toLowerCase();
        String host = hostOf(url);
        String text = clean(title + " " + snippet + " " + url).toLowerCase();
        if (!lowerUrl.startsWith("http") || host.isBlank() || host.contains("bing.com") || host.contains("duckduckgo.com")) {
            return false;
        }
        if (isSpecificJobUrl(title, snippet, url)) {
            return false;
        }
        boolean knownJobSite = isKnownJobSite(host);
        boolean listPath = containsAny(lowerUrl, List.of(
                "/web/geek/job", "/search", "/sou", "/s?", "/jobs?", "/joblist", "/job-list",
                "/job/search", "/recruit", "/career", "/careers", "query=", "keyword=", "keywords=", "searchkey=", "q="
        ));
        boolean jobText = containsAny(text, List.of("招聘", "职位", "岗位", "社招", "校招", "job", "career", "工程师", "开发"));
        boolean exclude = containsAny(text, List.of("培训", "课程", "百科", "文库", "简历模板", "面试题"));
        return jobText && !exclude && (knownJobSite || listPath);
    }

    private boolean isLikelyJobResult(String title, String snippet, String url) {
        String host = hostOf(url);
        String text = clean(title + " " + snippet + " " + url).toLowerCase();
        if (host.isBlank() || host.contains("bing.com") || host.contains("duckduckgo.com")) {
            return false;
        }
        if (!isSpecificJobUrl(title, snippet, url)) {
            return false;
        }
        boolean knownJobSite = isKnownJobSite(host);
        boolean jobText = containsAny(text, List.of("招聘", "职位", "岗位", "社招", "校招", "job", "career", "工程师"));
        boolean exclude = containsAny(text, List.of("培训", "课程", "百科", "文库", "简历模板", "面试题"));
        return jobText && !exclude && (knownJobSite || containsAny(text, List.of("薪资", "经验", "本科", "投递", "立即沟通")));
    }

    private boolean isSpecificJobUrl(String title, String snippet, String url) {
        String lowerUrl = clean(url).toLowerCase();
        String host = hostOf(url);
        String text = clean(title + " " + snippet).toLowerCase();
        if (!lowerUrl.startsWith("http")) {
            return false;
        }
        if (containsAny(lowerUrl, List.of(
                "/search", "/sou", "/s?", "/jobs?", "/joblist", "/job-list", "/job/search",
                "/web/geek/job", "query=", "keyword=", "keywords=", "searchkey="
        ))) {
            return false;
        }
        if (host.contains("zhipin.com")) {
            return lowerUrl.contains("/job_detail/");
        }
        if (host.contains("liepin.com")) {
            return lowerUrl.contains("/job/") || lowerUrl.contains("/a/");
        }
        if (host.contains("51job.com")) {
            return lowerUrl.contains("jobs.51job.com") || lowerUrl.matches(".*[/_-]job[/_-].*");
        }
        if (host.contains("zhaopin.com")) {
            return lowerUrl.contains("/jobs/detail/") || lowerUrl.contains("/jobdetail/");
        }
        if (host.contains("lagou.com")) {
            return lowerUrl.contains("/jobs/") || lowerUrl.contains("/wn/jobs/");
        }
        if (host.contains("jobui.com")) {
            return lowerUrl.contains("/job/") || lowerUrl.contains("/company/");
        }
        if (host.contains("nowcoder.com")) {
            return lowerUrl.contains("/jobs/") || lowerUrl.contains("/job/");
        }
        if (host.contains("maimai.cn")) {
            return lowerUrl.contains("/job");
        }
        if (host.contains("jobs.bytedance.com") || host.contains("job.toutiao.com")) {
            return lowerUrl.contains("/position/") || lowerUrl.contains("position");
        }
        if (host.contains("careers.tencent.com")) {
            return lowerUrl.contains("jobdesc") || lowerUrl.contains("jobdetail") || lowerUrl.contains("/job/");
        }
        if (host.contains("jobs.alibaba.com")) {
            return lowerUrl.contains("position-detail") || lowerUrl.contains("/position/");
        }
        if (host.contains("mokahr.com")) {
            return lowerUrl.contains("/job/") || lowerUrl.contains("/jobs/");
        }
        boolean companyCareerHost = containsAny(host, List.of("jobs.", "career.", "careers.", "campus.", "moseeker.com"));
        boolean directPath = containsAny(lowerUrl, List.of("/job/", "/jobs/", "/jobdesc", "/jobdetail", "/career/", "/careers/", "/position/", "/positions/", "/position-detail/", "/positiondetail/", "/recruit/", "/hire/"));
        boolean detailText = containsAny(text, List.of("薪资", "经验", "本科", "大专", "硕士", "投递", "岗位职责", "职位描述", "任职要求"));
        return (companyCareerHost || directPath) && detailText;
    }

    private boolean isKnownJobSite(String host) {
        return containsAny(host, KNOWN_JOB_SITE_MARKERS);
    }

    private String landingJobTitle(String anchorText, String fallbackTitle, String block) {
        String title = clean(anchorText);
        boolean actionText = containsAny(title, List.of("查看", "详情", "申请", "投递", "沟通", "更多"));
        if (!hasText(title) || actionText) {
            String blockTitle = firstUsefulSegment(htmlText(block), List.of(title));
            title = hasText(blockTitle) ? blockTitle : cleanTitle(fallbackTitle);
        }
        if (!containsAny(title, List.of("招聘", "职位", "岗位", "工程师", "开发", "Java", "后端"))) {
            String blockTitle = firstUsefulSegment(htmlText(block), List.of(title));
            if (hasText(blockTitle) && blockTitle.length() <= 50) {
                title = blockTitle;
            }
        }
        return title;
    }

    private String cleanTitle(String title) {
        String text = htmlText(title);
        for (String separator : List.of(" - ", " _ ", " | ", "丨", "—")) {
            int index = text.indexOf(separator);
            if (index > 0) {
                String left = text.substring(0, index).trim();
                if (containsAny(left, List.of("招聘", "职位", "岗位", "工程师", "开发", "Java", "后端"))) {
                    return left;
                }
            }
        }
        return text.replaceAll("\\s*[-_—|丨].*?(招聘|人才|找工作|BOSS直聘|猎聘|智联招聘|前程无忧).*$", "").trim();
    }

    private String companyFromTitle(String title) {
        String text = htmlText(title);
        String[] separators = {" - ", " _ ", " | ", "丨", "—"};
        for (String separator : separators) {
            int index = text.indexOf(separator);
            if (index > 0 && index + separator.length() < text.length()) {
                String right = text.substring(index + separator.length()).trim();
                right = right.replaceAll("(招聘|职位|岗位|BOSS直聘|猎聘|智联招聘|前程无忧).*", "").trim();
                if (hasText(right) && right.length() <= 40) {
                    return right;
                }
            }
        }
        return "";
    }

    private String extractSalary(String text) {
        Matcher matcher = Pattern.compile("(\\d{1,3}\\s*[-~至]\\s*\\d{1,3}\\s*[kK万]|\\d{1,3}\\s*[kK]\\s*[-~至]\\s*\\d{1,3}\\s*[kK]|\\d{1,3}\\s*[-~至]\\s*\\d{1,3}\\s*元/天)")
                .matcher(clean(text));
        return matcher.find() ? matcher.group(1).replaceAll("\\s+", "") : "";
    }

    private String extractLocation(String text) {
        for (String location : List.of("北京", "上海", "广州", "深圳", "杭州", "南京", "苏州", "成都", "武汉", "西安", "长沙", "重庆", "天津", "郑州", "合肥", "厦门", "青岛", "大连", "宁波", "无锡")) {
            if (clean(text).contains(location)) {
                return location;
            }
        }
        return "";
    }

    private List<String> extractSearchTags(String text, String url) {
        List<String> tags = new ArrayList<>();
        String source = clean(text);
        for (String candidate : List.of("Java", "Spring Boot", "Spring Cloud", "MySQL", "Redis", "MyBatis", "微服务", "后端", "本科", "大专", "硕士", "不限", "经验", "校招", "社招")) {
            if (containsAny(source, List.of(candidate))) {
                addIfPresent(tags, candidate);
            }
        }
        addIfPresent(tags, hostLabel(url));
        return List.copyOf(tags);
    }

    private String normalizeSearchUrl(String href) {
        String value = decodeEntities(clean(href));
        if (value.startsWith("//")) {
            value = "https:" + value;
        }
        if (value.startsWith("/l/") || value.contains("duckduckgo.com/l/")) {
            String decoded = queryParam(value, "uddg");
            if (hasText(decoded)) {
                return decoded;
            }
        }
        String bingTarget = queryParam(value, "u");
        if (hasText(bingTarget) && bingTarget.startsWith("http")) {
            return bingTarget;
        }
        String decodedBingTarget = decodeBingTarget(bingTarget);
        if (hasText(decodedBingTarget)) {
            return decodedBingTarget;
        }
        if (value.startsWith("/ck/") || value.contains("bing.com/ck/")) {
            return "";
        }
        return normalizeUrl(value);
    }

    private String decodeBingTarget(String value) {
        String target = clean(value);
        if (!target.startsWith("a1") || target.length() <= 2) {
            return "";
        }
        try {
            String encoded = target.substring(2);
            int padding = (4 - encoded.length() % 4) % 4;
            encoded = encoded + "=".repeat(padding);
            String decoded = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return decoded.startsWith("http") ? decoded : "";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private String normalizeUrlAgainst(String pageUrl, String href) {
        String value = decodeEntities(clean(href));
        if (!hasText(value)
                || value.startsWith("#")
                || value.toLowerCase().startsWith("javascript:")
                || value.toLowerCase().startsWith("mailto:")
                || value.toLowerCase().startsWith("tel:")) {
            return "";
        }
        if (value.startsWith("//")) {
            return "https:" + value;
        }
        try {
            return URI.create(pageUrl).resolve(value).toString();
        } catch (IllegalArgumentException error) {
            return normalizeUrl(value);
        }
    }

    private String queryParam(String url, String name) {
        try {
            URI uri = URI.create(url.startsWith("http") ? url : "https://duckduckgo.com" + url);
            String query = uri.getRawQuery();
            if (!hasText(query)) {
                return "";
            }
            for (String part : query.split("&")) {
                int index = part.indexOf('=');
                if (index <= 0) {
                    continue;
                }
                String key = URLDecoder.decode(part.substring(0, index), StandardCharsets.UTF_8);
                if (name.equals(key)) {
                    return URLDecoder.decode(part.substring(index + 1), StandardCharsets.UTF_8);
                }
            }
        } catch (IllegalArgumentException ignored) {
            return "";
        }
        return "";
    }

    private String hostLabel(String url) {
        String host = hostOf(url);
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        return host;
    }

    private String originOf(String url) {
        try {
            URI uri = URI.create(clean(url));
            String host = clean(uri.getHost());
            if (!hasText(host)) {
                return "";
            }
            String scheme = hasText(uri.getScheme()) ? uri.getScheme() : "https";
            String port = uri.getPort() > 0 ? ":" + uri.getPort() : "";
            return scheme + "://" + host + port + "/";
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private String hostOf(String url) {
        try {
            URI uri = URI.create(clean(url));
            return clean(uri.getHost()).toLowerCase();
        } catch (IllegalArgumentException error) {
            return "";
        }
    }

    private String safeHtml(String html) {
        return html == null ? "" : html;
    }

    private HttpRequest htmlRequest(String url, String referer, SearchBudget budget) throws HttpTimeoutException {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(budget.requestTimeout(18))
                .header("User-Agent", desktopUserAgent())
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", referer)
                .GET()
                .build();
    }

    private HttpRequest textRequest(String url, String referer, SearchBudget budget) throws HttpTimeoutException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(budget.requestTimeout(8))
                .header("User-Agent", desktopUserAgent())
                .header("Accept", "text/plain, text/markdown, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", referer)
                .GET();
        if (hasText(jinaApiKey)) {
            builder.header("Authorization", "Bearer " + jinaApiKey);
        }
        return builder.build();
    }

    private HttpRequest jsonRequest(String url, String referer, String userAgent, SearchBudget budget) throws HttpTimeoutException {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(budget.requestTimeout(5))
                .header("User-Agent", userAgent)
                .header("Accept", "application/json, text/plain, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .header("Referer", referer)
                .header("X-Requested-With", "XMLHttpRequest")
                .GET()
                .build();
    }

    private String desktopUserAgent() {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Safari/537.36";
    }

    private String mobileUserAgent() {
        return "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148";
    }

    private boolean isSuccess(int statusCode) {
        return statusCode >= 200 && statusCode < 300;
    }

    private JsonNode findArray(JsonNode node, List<String> names) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isObject()) {
            for (String name : names) {
                JsonNode value = node.get(name);
                if (value != null && value.isArray()) {
                    return value;
                }
            }
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                JsonNode value = findArray(fields.next().getValue(), names);
                if (value != null) {
                    return value;
                }
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                JsonNode value = findArray(item, names);
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private JsonNode findTextNode(JsonNode node, List<String> names) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        if (node.isObject()) {
            for (String name : names) {
                JsonNode value = node.get(name);
                if (value != null && value.isTextual()) {
                    return value;
                }
            }
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                JsonNode value = findTextNode(fields.next().getValue(), names);
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private String firstText(JsonNode node, String... fieldNames) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        for (String fieldName : fieldNames) {
            JsonNode value = node.get(fieldName);
            if (value == null || value.isNull()) {
                continue;
            }
            if (value.isTextual() || value.isNumber() || value.isBoolean()) {
                String text = clean(value.asText());
                if (hasText(text)) {
                    return text;
                }
            }
        }
        return "";
    }

    private List<String> jsonTags(JsonNode item) {
        List<String> tags = new ArrayList<>();
        addTags(tags, item.get("jobLabels"));
        addTags(tags, item.get("skills"));
        addTags(tags, item.get("welfareList"));
        addTags(tags, item.get("brandIndustry"));
        addIfPresent(tags, firstText(item, "jobExperience", "experienceName"));
        addIfPresent(tags, firstText(item, "jobDegree", "degreeName"));
        return List.copyOf(tags.stream().distinct().limit(12).toList());
    }

    private void addTags(List<String> tags, JsonNode node) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item.isTextual() || item.isNumber()) {
                    addIfPresent(tags, item.asText());
                } else {
                    addIfPresent(tags, firstText(item, "name", "label", "value", "text"));
                }
            }
        } else if (node.isTextual()) {
            for (String value : node.asText().split("[,，/、\\s]+")) {
                addIfPresent(tags, value);
            }
        }
    }

    private void addIfPresent(List<String> values, String value) {
        String text = clean(value);
        if (hasText(text) && values.stream().noneMatch(text::equals)) {
            values.add(text);
        }
    }

    private String jobDetailUrl(JsonNode item) {
        String directUrl = firstText(item, "jobUrl", "url", "detailUrl");
        if (hasText(directUrl)) {
            return normalizeUrl(directUrl);
        }
        String jobId = firstText(item, "encryptJobId", "encryptId", "jobId", "positionId");
        if (!hasText(jobId)) {
            return BASE_URL;
        }
        StringBuilder url = new StringBuilder(BASE_URL)
                .append("/job_detail/")
                .append(jobId)
                .append(".html");
        List<String> params = new ArrayList<>();
        String lid = firstText(item, "lid");
        String securityId = firstText(item, "securityId", "security_id");
        if (hasText(lid)) {
            params.add("lid=" + URLEncoder.encode(lid, StandardCharsets.UTF_8));
        }
        if (hasText(securityId)) {
            params.add("securityId=" + URLEncoder.encode(securityId, StandardCharsets.UTF_8));
        }
        if (!params.isEmpty()) {
            url.append("?").append(String.join("&", params));
        }
        return url.toString();
    }

    private String joinDistinct(String delimiter, String... values) {
        List<String> parts = new ArrayList<>();
        for (String value : values) {
            String text = clean(value);
            if (hasText(text) && parts.stream().noneMatch(text::equals)) {
                parts.add(text);
            }
        }
        return String.join(delimiter, parts);
    }

    private String normalizeUrl(String href) {
        String value = clean(href);
        if (value.startsWith("//")) {
            return "https:" + value;
        }
        if (value.startsWith("/")) {
            return BASE_URL + value;
        }
        return value;
    }

    private RelatedJobResult fallback(String keyword, String searchUrl, String message) {
        List<RelatedJob> entries = fallbackSearchEntries(keyword, searchUrl);
        String resolvedMessage = message + " 已改为展示多平台岗位搜索入口，真实岗位详情以招聘平台打开后的页面为准。";
        return new RelatedJobResult(SEARCH_ENTRY_SOURCE, keyword, searchUrl, resolvedMessage, entries);
    }

    private List<RelatedJob> fallbackSearchEntries(String keyword, String bossSearchUrl) {
        String value = choose(keyword, "软件开发工程师");
        List<RelatedJob> entries = new ArrayList<>();
        addSearchEntry(entries, "Boss直聘", value, bossSearchUrl);
        addSearchEntry(entries, "猎聘", value, "https://www.liepin.com/zhaopin/?key=" + url(value));
        addSearchEntry(entries, "前程无忧", value, "https://we.51job.com/pc/search?keyword=" + url(value));
        addSearchEntry(entries, "智联招聘", value, "https://sou.zhaopin.com/?kw=" + url(value));
        addSearchEntry(entries, "拉勾", value, "https://www.lagou.com/wn/jobs?kd=" + url(value));
        addSearchEntry(entries, "牛客招聘", value, "https://www.nowcoder.com/jobs/recommend/campus?jobName=" + url(value));
        return List.copyOf(entries);
    }

    private void addSearchEntry(List<RelatedJob> entries, String platform, String keyword, String url) {
        entries.add(new RelatedJob(
                platform + "：" + keyword,
                "招聘平台搜索入口",
                "",
                "",
                "",
                "",
                List.of("搜索入口", platform),
                SEARCH_ENTRY_SOURCE,
                url
        ));
    }

    private String url(String value) {
        return URLEncoder.encode(clean(value), StandardCharsets.UTF_8);
    }

    private String searchUrl(String keyword) {
        return BASE_URL + "/web/geek/job?query=" + URLEncoder.encode(keyword, StandardCharsets.UTF_8) + "&city=" + cityCode;
    }

    private String webSearchUrl(String keyword) {
        return "https://www.bing.com/search?q=" + URLEncoder.encode(keyword + " 招聘 岗位 职位", StandardCharsets.UTF_8);
    }

    private boolean isSecurityPage(String html) {
        String text = clean(html).toLowerCase();
        return text.contains("security-check")
                || text.contains("安全验证")
                || text.contains("请登录");
    }

    private Optional<ProxySelector> proxySelectorFromEnvironment() {
        String proxy = firstPresent(
                System.getenv("HTTPS_PROXY"),
                System.getenv("https_proxy"),
                System.getenv("HTTP_PROXY"),
                System.getenv("http_proxy")
        );
        if (!hasText(proxy)) {
            return Optional.empty();
        }
        try {
            URI proxyUri = URI.create(proxy.contains("://") ? proxy : "http://" + proxy);
            int port = proxyUri.getPort() > 0 ? proxyUri.getPort() : 80;
            return Optional.of(ProxySelector.of(new InetSocketAddress(proxyUri.getHost(), port)));
        } catch (IllegalArgumentException error) {
            return Optional.empty();
        }
    }

    private String firstPresent(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String choose(String candidate, String fallback) {
        return hasText(candidate) ? candidate : clean(fallback);
    }

    private String compact(String value, int maxLength) {
        String text = clean(value);
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    private String safeErrorMessage(Throwable error) {
        String message = error.getMessage();
        if (!hasText(message)) {
            message = error.getClass().getSimpleName();
        }
        return compact(message.replaceAll("\\s+", " "), 120);
    }

    private boolean containsAny(String source, List<String> values) {
        String text = clean(source).toLowerCase();
        return values.stream().anyMatch(value -> text.contains(clean(value).toLowerCase()));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}

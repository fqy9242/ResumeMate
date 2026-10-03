package top.codeflux.resumeMate.service;

import org.springframework.stereotype.Service;
import top.codeflux.resumeMate.domain.DashboardAnalytics;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardActivity;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardBreakdown;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardFilterOptions;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardMetric;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardOption;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardPeriod;
import top.codeflux.resumeMate.domain.DashboardAnalytics.DashboardTrendPoint;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository.ResumeFact;
import top.codeflux.resumeMate.persistence.DashboardAnalyticsRepository.TaskFact;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import static java.time.DayOfWeek.MONDAY;

@Service
public class DashboardAnalyticsService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> STATUS_VALUES = Set.of("ALL", "QUEUED", "PROCESSING", "COMPLETED", "FAILED");
    private static final Set<String> DEPARTMENT_VALUES = Set.of("ALL", "TECH", "PRODUCT", "OPERATIONS", "SUPPORT", "OTHER");
    private static final Set<String> SOURCE_VALUES = Set.of("ALL", "GENERATED", "UPLOADED");

    private static final List<DashboardOption> STATUS_OPTIONS = List.of(
            new DashboardOption("ALL", "全部状态"),
            new DashboardOption("QUEUED", "排队中"),
            new DashboardOption("PROCESSING", "生成中"),
            new DashboardOption("COMPLETED", "已完成"),
            new DashboardOption("FAILED", "失败")
    );
    private static final List<DashboardOption> DEPARTMENT_OPTIONS = List.of(
            new DashboardOption("ALL", "全部岗位方向"),
            new DashboardOption("TECH", "技术研发"),
            new DashboardOption("PRODUCT", "产品与设计"),
            new DashboardOption("OPERATIONS", "运营与市场"),
            new DashboardOption("SUPPORT", "职能与管理"),
            new DashboardOption("OTHER", "其他岗位")
    );
    private static final List<DashboardOption> SOURCE_OPTIONS = List.of(
            new DashboardOption("ALL", "全部来源"),
            new DashboardOption("GENERATED", "系统生成"),
            new DashboardOption("UPLOADED", "用户上传")
    );

    private final DashboardAnalyticsRepository repository;

    public DashboardAnalyticsService(DashboardAnalyticsRepository repository) {
        this.repository = repository;
    }

    public DashboardAnalytics getAnalytics(
            String from,
            String to,
            String status,
            String department,
            String source
    ) {
        DateRange period = resolveDateRange(from, to);
        String resolvedStatus = normalize(status, STATUS_VALUES);
        String resolvedDepartment = normalize(department, DEPARTMENT_VALUES);
        String resolvedSource = normalize(source, SOURCE_VALUES);

        List<ResumeFact> allResumes = repository.findResumeFacts(period.from().atStartOfDay(), period.to().plusDays(1).atStartOfDay());
        List<TaskFact> allTasks = repository.findTaskFacts(period.from().atStartOfDay(), period.to().plusDays(1).atStartOfDay());
        Map<String, TaskFact> taskByResume = allTasks.stream()
                .filter(task -> hasText(task.resumeId()))
                .collect(Collectors.toMap(
                        TaskFact::resumeId,
                        Function.identity(),
                        (left, right) -> activityTime(left).isAfter(activityTime(right)) ? left : right
                ));

        List<ResumeFact> resumes = allResumes.stream()
                .filter(item -> matchesDepartment(item.position(), resolvedDepartment))
                .filter(item -> matchesSource(item.sourceType(), resolvedSource))
                .filter(item -> matchesResumeStatus(item, taskByResume, resolvedStatus))
                .toList();
        List<TaskFact> tasks = allTasks.stream()
                .filter(item -> matchesDepartment(item.targetRole(), resolvedDepartment))
                .filter(item -> !"UPLOADED".equals(resolvedSource))
                .filter(item -> "ALL".equals(resolvedStatus) || resolvedStatus.equals(normalizeStatus(item.status())))
                .toList();

        Bucket bucket = bucketFor(period);
        return new DashboardAnalytics(
                new DashboardPeriod(
                        period.from().format(DATE_FORMAT),
                        period.to().format(DATE_FORMAT),
                        bucket.name(),
                        period.from().format(DATE_FORMAT) + " 至 " + period.to().format(DATE_FORMAT)
                                + "，共 " + (period.to().toEpochDay() - period.from().toEpochDay() + 1) + " 天"
                ),
                new DashboardFilterOptions(STATUS_OPTIONS, DEPARTMENT_OPTIONS, SOURCE_OPTIONS),
                buildMetrics(resumes, tasks),
                buildTrend(period, bucket, resumes, tasks),
                statusBreakdown(tasks),
                departmentBreakdown(resumes),
                sourceBreakdown(resumes),
                scoreBreakdown(resumes),
                recentActivities(resumes, tasks),
                LocalDateTime.now().format(TIME_FORMAT)
        );
    }

    private List<DashboardMetric> buildMetrics(List<ResumeFact> resumes, List<TaskFact> tasks) {
        List<Integer> scores = resumes.stream().map(ResumeFact::score).filter(value -> value != null).toList();
        String averageScore = scores.isEmpty()
                ? "--"
                : String.format(Locale.ROOT, "%.1f", scores.stream().mapToInt(Integer::intValue).average().orElse(0));
        long publicCount = resumes.stream().filter(ResumeFact::publicVisible).count();
        long completed = tasks.stream().filter(task -> "COMPLETED".equals(normalizeStatus(task.status()))).count();
        long failed = tasks.stream().filter(task -> "FAILED".equals(normalizeStatus(task.status()))).count();
        long terminal = completed + failed;
        String successRate = terminal == 0 ? "--" : String.valueOf(Math.round(completed * 100.0 / terminal));
        long engagement = resumes.stream()
                .mapToLong(item -> Math.max(0, item.viewCount()) + Math.max(0, item.reactionCount()) + Math.max(0, item.commentCount()))
                .sum();

        return List.of(
                new DashboardMetric("RESUMES", "简历资产", String.valueOf(resumes.size()), "份",
                        "包含系统生成与用户上传", "blue"),
                new DashboardMetric("SCORE", "平均评分", averageScore, "分",
                        scores.size() + " 份简历已完成评分", "cyan"),
                new DashboardMetric("SUCCESS_RATE", "生成成功率", successRate, "%",
                        terminal + " 个终态任务，失败 " + failed + " 个", "green"),
                new DashboardMetric("ENGAGEMENT", "社区触达", String.valueOf(engagement), "次",
                        publicCount + " 份公开简历的浏览与互动", "orange")
        );
    }

    private List<DashboardTrendPoint> buildTrend(
            DateRange period,
            Bucket bucket,
            List<ResumeFact> resumes,
            List<TaskFact> tasks
    ) {
        TreeMap<LocalDate, MutableTrend> values = new TreeMap<>();
        LocalDate cursor = bucketStart(period.from(), bucket);
        LocalDate end = bucketStart(period.to(), bucket);
        while (!cursor.isAfter(end)) {
            values.put(cursor, new MutableTrend());
            cursor = nextBucket(cursor, bucket);
        }
        for (ResumeFact item : resumes) {
            LocalDate key = bucketStart(item.createdAt().toLocalDate(), bucket);
            MutableTrend trend = values.computeIfAbsent(key, ignored -> new MutableTrend());
            if ("uploaded".equalsIgnoreCase(clean(item.sourceType()))) {
                trend.uploaded++;
            } else {
                trend.generated++;
            }
        }
        for (TaskFact item : tasks) {
            LocalDate key = bucketStart(item.createdAt().toLocalDate(), bucket);
            MutableTrend trend = values.computeIfAbsent(key, ignored -> new MutableTrend());
            if ("COMPLETED".equals(normalizeStatus(item.status()))) {
                trend.completed++;
            } else if ("FAILED".equals(normalizeStatus(item.status()))) {
                trend.failed++;
            }
        }
        return values.entrySet().stream()
                .map(entry -> new DashboardTrendPoint(
                        bucketLabel(entry.getKey(), bucket),
                        entry.getKey().format(DATE_FORMAT),
                        entry.getValue().generated,
                        entry.getValue().uploaded,
                        entry.getValue().completed,
                        entry.getValue().failed
                ))
                .toList();
    }

    private List<DashboardBreakdown> statusBreakdown(List<TaskFact> tasks) {
        Map<String, Long> counts = tasks.stream().collect(Collectors.groupingBy(
                item -> normalizeStatus(item.status()),
                LinkedHashMap::new,
                Collectors.counting()
        ));
        return STATUS_OPTIONS.stream()
                .filter(option -> !"ALL".equals(option.value()))
                .map(option -> new DashboardBreakdown(option.value(), option.label(), counts.getOrDefault(option.value(), 0L)))
                .toList();
    }

    private List<DashboardBreakdown> departmentBreakdown(List<ResumeFact> resumes) {
        Map<String, Long> counts = resumes.stream().collect(Collectors.groupingBy(
                item -> departmentOf(item.position()),
                LinkedHashMap::new,
                Collectors.counting()
        ));
        return DEPARTMENT_OPTIONS.stream()
                .filter(option -> !"ALL".equals(option.value()))
                .map(option -> new DashboardBreakdown(option.value(), option.label(), counts.getOrDefault(option.value(), 0L)))
                .toList();
    }

    private List<DashboardBreakdown> sourceBreakdown(List<ResumeFact> resumes) {
        long generated = resumes.stream().filter(item -> !"uploaded".equalsIgnoreCase(clean(item.sourceType()))).count();
        long uploaded = resumes.size() - generated;
        return List.of(
                new DashboardBreakdown("GENERATED", "系统生成", generated),
                new DashboardBreakdown("UPLOADED", "用户上传", uploaded)
        );
    }

    private List<DashboardBreakdown> scoreBreakdown(List<ResumeFact> resumes) {
        long unreviewed = resumes.stream().filter(item -> item.score() == null).count();
        long below60 = resumes.stream().filter(item -> scoreIn(item, 0, 59)).count();
        long from60 = resumes.stream().filter(item -> scoreIn(item, 60, 69)).count();
        long from70 = resumes.stream().filter(item -> scoreIn(item, 70, 79)).count();
        long from80 = resumes.stream().filter(item -> scoreIn(item, 80, 89)).count();
        long from90 = resumes.stream().filter(item -> scoreIn(item, 90, 100)).count();
        return List.of(
                new DashboardBreakdown("UNREVIEWED", "未评分", unreviewed),
                new DashboardBreakdown("BELOW_60", "60分以下", below60),
                new DashboardBreakdown("SCORE_60", "60-69分", from60),
                new DashboardBreakdown("SCORE_70", "70-79分", from70),
                new DashboardBreakdown("SCORE_80", "80-89分", from80),
                new DashboardBreakdown("SCORE_90", "90-100分", from90)
        );
    }

    private List<DashboardActivity> recentActivities(List<ResumeFact> resumes, List<TaskFact> tasks) {
        List<ActivityEnvelope> values = new ArrayList<>();
        for (ResumeFact item : resumes) {
            String status = item.publicVisible() ? "PUBLIC" : "PRIVATE";
            values.add(new ActivityEnvelope(
                    activityTime(item),
                    new DashboardActivity(
                            item.id(),
                            "RESUME",
                            choose(item.name(), "未命名简历"),
                            sourceLabel(item.sourceType()) + " · " + choose(item.position(), "未填写目标岗位"),
                            status,
                            item.publicVisible() ? "已公开" : "私有",
                            formatTime(activityTime(item))
                    )
            ));
        }
        for (TaskFact item : tasks) {
            String status = normalizeStatus(item.status());
            values.add(new ActivityEnvelope(
                    activityTime(item),
                    new DashboardActivity(
                            item.id(),
                            "TASK",
                            choose(item.targetRole(), "通用岗位") + "简历生成",
                            choose(item.templateTitle(), "默认模板") + " · 进度 " + Math.max(0, Math.min(100, item.progress())) + "%",
                            status,
                            statusLabel(status),
                            formatTime(activityTime(item))
                    )
            ));
        }
        return values.stream()
                .sorted(Comparator.comparing(ActivityEnvelope::occurredAt).reversed())
                .limit(8)
                .map(ActivityEnvelope::activity)
                .toList();
    }

    private boolean matchesResumeStatus(ResumeFact resume, Map<String, TaskFact> taskByResume, String status) {
        if ("ALL".equals(status)) {
            return true;
        }
        TaskFact task = taskByResume.get(resume.id());
        String effectiveStatus = task == null ? "COMPLETED" : normalizeStatus(task.status());
        return status.equals(effectiveStatus);
    }

    private boolean matchesDepartment(String position, String department) {
        return "ALL".equals(department) || department.equals(departmentOf(position));
    }

    private boolean matchesSource(String sourceType, String source) {
        if ("ALL".equals(source)) {
            return true;
        }
        String actual = "uploaded".equalsIgnoreCase(clean(sourceType)) ? "UPLOADED" : "GENERATED";
        return source.equals(actual);
    }

    private String departmentOf(String position) {
        String value = clean(position).toLowerCase(Locale.ROOT);
        if (containsAny(value, "java", "前端", "后端", "开发", "算法", "ai", "人工智能", "数据", "测试", "运维",
                "嵌入式", "软件", "架构", "工程师", "网络", "安全", "机房", "维修")) {
            return "TECH";
        }
        if (containsAny(value, "产品", "设计", "ui", "ux", "交互", "视觉")) {
            return "PRODUCT";
        }
        if (containsAny(value, "运营", "市场", "销售", "商务", "新媒体", "内容", "电商", "品牌")) {
            return "OPERATIONS";
        }
        if (containsAny(value, "人力", "行政", "财务", "会计", "法务", "文员", "采购", "客服", "管理")) {
            return "SUPPORT";
        }
        return "OTHER";
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean scoreIn(ResumeFact item, int min, int max) {
        return item.score() != null && item.score() >= min && item.score() <= max;
    }

    private DateRange resolveDateRange(String from, String to) {
        LocalDate resolvedTo = parseDate(to, LocalDate.now());
        LocalDate resolvedFrom = parseDate(from, resolvedTo.minusDays(179));
        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new IllegalArgumentException("开始日期不能晚于结束日期");
        }
        if (resolvedTo.toEpochDay() - resolvedFrom.toEpochDay() > 730) {
            throw new IllegalArgumentException("单次统计的时间范围不能超过两年");
        }
        return new DateRange(resolvedFrom, resolvedTo);
    }

    private LocalDate parseDate(String value, LocalDate fallback) {
        if (!hasText(value)) {
            return fallback;
        }
        try {
            return LocalDate.parse(value.trim(), DATE_FORMAT);
        } catch (DateTimeParseException error) {
            throw new IllegalArgumentException("日期格式应为 yyyy-MM-dd");
        }
    }

    private Bucket bucketFor(DateRange period) {
        long days = period.to().toEpochDay() - period.from().toEpochDay() + 1;
        if (days <= 45) {
            return Bucket.DAY;
        }
        if (days <= 180) {
            return Bucket.WEEK;
        }
        return Bucket.MONTH;
    }

    private LocalDate bucketStart(LocalDate value, Bucket bucket) {
        return switch (bucket) {
            case DAY -> value;
            case WEEK -> value.with(TemporalAdjusters.previousOrSame(MONDAY));
            case MONTH -> YearMonth.from(value).atDay(1);
        };
    }

    private LocalDate nextBucket(LocalDate value, Bucket bucket) {
        return switch (bucket) {
            case DAY -> value.plusDays(1);
            case WEEK -> value.plusWeeks(1);
            case MONTH -> value.plusMonths(1);
        };
    }

    private String bucketLabel(LocalDate value, Bucket bucket) {
        return switch (bucket) {
            case DAY, WEEK -> value.format(DateTimeFormatter.ofPattern("MM-dd"));
            case MONTH -> value.format(DateTimeFormatter.ofPattern("yyyy-MM"));
        };
    }

    private String normalize(String value, Set<String> allowed) {
        String normalized = clean(value).toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : "ALL";
    }

    private String normalizeStatus(String status) {
        String normalized = clean(status).toUpperCase(Locale.ROOT);
        return STATUS_VALUES.contains(normalized) && !"ALL".equals(normalized) ? normalized : "QUEUED";
    }

    private String statusLabel(String status) {
        return STATUS_OPTIONS.stream()
                .filter(option -> option.value().equals(status))
                .map(DashboardOption::label)
                .findFirst()
                .orElse("未知状态");
    }

    private String sourceLabel(String sourceType) {
        return "uploaded".equalsIgnoreCase(clean(sourceType)) ? "用户上传" : "系统生成";
    }

    private LocalDateTime activityTime(ResumeFact item) {
        return item.updatedAt() == null ? item.createdAt() : item.updatedAt();
    }

    private LocalDateTime activityTime(TaskFact item) {
        return item.updatedAt() == null ? item.createdAt() : item.updatedAt();
    }

    private String formatTime(LocalDateTime value) {
        return value == null ? "" : value.format(TIME_FORMAT);
    }

    private String choose(String value, String fallback) {
        return hasText(value) ? value.trim() : fallback;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private enum Bucket {
        DAY,
        WEEK,
        MONTH
    }

    private record DateRange(LocalDate from, LocalDate to) {
    }

    private record ActivityEnvelope(LocalDateTime occurredAt, DashboardActivity activity) {
    }

    private static final class MutableTrend {
        private int generated;
        private int uploaded;
        private int completed;
        private int failed;
    }
}

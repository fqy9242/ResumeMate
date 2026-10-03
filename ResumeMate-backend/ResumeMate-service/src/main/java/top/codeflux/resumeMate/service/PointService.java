package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.codeflux.resumeMate.domain.PointModels.PointAccount;
import top.codeflux.resumeMate.domain.PointModels.PointRule;
import top.codeflux.resumeMate.domain.PointModels.PointSummary;
import top.codeflux.resumeMate.domain.PointModels.PointTask;
import top.codeflux.resumeMate.domain.PointModels.PointTransaction;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.PointRepository;

import java.util.List;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Service
public class PointService {

    private static final Logger log = LoggerFactory.getLogger(PointService.class);

    private static final List<TaskDefinition> TASK_DEFINITIONS = List.of(
            new TaskDefinition("DAILY_LOGIN", "每日登录", "每天登录一次即可领取积分。", 10),
            new TaskDefinition("PROFILE_COMPLETE", "完善个人资料", "补全姓名、联系方式、学历和个人简介。", 20),
            new TaskDefinition("UPLOAD_RESUME", "上传已有简历", "上传一份历史简历，获得自动评分和建议。", 15),
            new TaskDefinition("PUBLIC_RESUME", "公开一份简历", "将一份简历公开到社区，参与交流。", 10),
            new TaskDefinition("GENERATE_RESUME", "完成首次生成", "根据目标职位完成一份系统生成的简历。", 30)
    );

    private final PointRepository pointRepository;
    private final int initialBalance;
    private final int jdAnalysisCost;
    private final int matchAnalysisCost;
    private final int resumeOptimizationCost;
    private final int skillExtractionCost;
    private final int projectOptimizationCost;
    private final int resumeReviewCost;
    private final int profileDiagnosisCost;
    private final int profileIntroductionCost;
    private final int helpAssistantCost;
    private final int relatedJobsCost;
    private final int resumeGenerationCost;
    private final int resumeGuidanceCost;
    private final int communityDailyLimit;
    private final int communityLikeReward;
    private final int communityFavoriteReward;
    private final int communityCommentReward;

    public PointService(
            PointRepository pointRepository,
            @Value("${resumemate.points.initial-balance:100}") int initialBalance,
            @Value("${resumemate.points.cost.jd-analysis:10}") int jdAnalysisCost,
            @Value("${resumemate.points.cost.match-analysis:10}") int matchAnalysisCost,
            @Value("${resumemate.points.cost.resume-optimization:8}") int resumeOptimizationCost,
            @Value("${resumemate.points.cost.skill-extraction:5}") int skillExtractionCost,
            @Value("${resumemate.points.cost.project-optimization:5}") int projectOptimizationCost,
            @Value("${resumemate.points.cost.resume-review:8}") int resumeReviewCost,
            @Value("${resumemate.points.cost.profile-diagnosis:5}") int profileDiagnosisCost,
            @Value("${resumemate.points.cost.profile-introduction:5}") int profileIntroductionCost,
            @Value("${resumemate.points.cost.help-assistant:2}") int helpAssistantCost,
            @Value("${resumemate.points.cost.related-jobs:5}") int relatedJobsCost,
            @Value("${resumemate.points.cost.resume-generation:20}") int resumeGenerationCost,
            @Value("${resumemate.points.cost.resume-guidance:5}") int resumeGuidanceCost,
            @Value("${resumemate.points.community.daily-limit:50}") int communityDailyLimit,
            @Value("${resumemate.points.community.like-reward:2}") int communityLikeReward,
            @Value("${resumemate.points.community.favorite-reward:3}") int communityFavoriteReward,
            @Value("${resumemate.points.community.comment-reward:5}") int communityCommentReward
    ) {
        this.pointRepository = pointRepository;
        this.initialBalance = Math.max(0, initialBalance);
        this.jdAnalysisCost = Math.max(0, jdAnalysisCost);
        this.matchAnalysisCost = Math.max(0, matchAnalysisCost);
        this.resumeOptimizationCost = Math.max(0, resumeOptimizationCost);
        this.skillExtractionCost = Math.max(0, skillExtractionCost);
        this.projectOptimizationCost = Math.max(0, projectOptimizationCost);
        this.resumeReviewCost = Math.max(0, resumeReviewCost);
        this.profileDiagnosisCost = Math.max(0, profileDiagnosisCost);
        this.profileIntroductionCost = Math.max(0, profileIntroductionCost);
        this.helpAssistantCost = Math.max(0, helpAssistantCost);
        this.relatedJobsCost = Math.max(0, relatedJobsCost);
        this.resumeGenerationCost = Math.max(0, resumeGenerationCost);
        this.resumeGuidanceCost = Math.max(0, resumeGuidanceCost);
        this.communityDailyLimit = Math.max(0, communityDailyLimit);
        this.communityLikeReward = Math.max(0, communityLikeReward);
        this.communityFavoriteReward = Math.max(0, communityFavoriteReward);
        this.communityCommentReward = Math.max(0, communityCommentReward);
    }

    @Transactional
    public PointSummary getSummary() {
        String userId = CurrentUserContext.requiredUserId();
        ensureAccount(userId);
        tryRewardTask(userId, "DAILY_LOGIN");
        PointAccount account = pointRepository.findAccount(userId);
        Set<String> completed = pointRepository.findCompletedTaskCodes(userId);
        List<PointTask> tasks = TASK_DEFINITIONS.stream()
                .map(task -> new PointTask(
                        task.code(),
                        task.title(),
                        task.description(),
                        task.rewardPoints(),
                        isTaskCompleted(task, completed),
                        ""
                ))
                .toList();
        return new PointSummary(account, tasks, pointRepository.findRecentTransactions(userId, 20), communityRules());
    }

    @Transactional
    public void spend(String featureCode, String description, String referenceId) {
        String userId = CurrentUserContext.requiredUserId();
        ensureAccount(userId);
        int cost = costOf(featureCode);
        if (cost == 0) {
            return;
        }
        pointRepository.spendPoints(userId, cost, description, safeReference(referenceId));
    }

    @Transactional
    public void refund(String featureCode, String referenceId, String description) {
        String userId = CurrentUserContext.requiredUserId();
        ensureAccount(userId);
        int cost = costOf(featureCode);
        if (cost == 0) {
            return;
        }
        pointRepository.addPoints(
                userId,
                cost,
                "REFUND",
                description,
                "REFUND_" + featureCode,
                safeReference(referenceId)
        );
    }

    public void tryRewardTask(String taskCode) {
        try {
            String userId = CurrentUserContext.requiredUserId();
            tryRewardTask(userId, taskCode);
        } catch (RuntimeException error) {
            log.warn("Failed to reward point task: {}", taskCode, error);
        }
    }

    public void tryRewardTaskForUser(String userId, String taskCode) {
        try {
            if (userId == null || userId.isBlank()) {
                return;
            }
            tryRewardTask(userId, taskCode);
        } catch (RuntimeException error) {
            log.warn("Failed to reward point task for user: {}", taskCode, error);
        }
    }

    @Transactional
    public boolean rewardTask(String taskCode) {
        String userId = CurrentUserContext.requiredUserId();
        return tryRewardTask(userId, taskCode);
    }

    @Transactional
    public boolean rewardTaskForUser(String userId, String taskCode) {
        if (userId == null || userId.isBlank()) {
            return false;
        }
        return tryRewardTask(userId, taskCode);
    }

    @Transactional
    public int rewardCommunityEvent(String ownerUserId, String actorUserId, String eventType, String referenceId) {
        if (ownerUserId == null || ownerUserId.isBlank() || ownerUserId.equals(actorUserId)) {
            return 0;
        }
        ensureAccount(ownerUserId);
        CommunityReward reward = communityReward(eventType);
        return pointRepository.addCommunityPoints(
                ownerUserId,
                reward.points(),
                communityDailyLimit,
                reward.description(),
                reward.sourceCode(),
                referenceId
        );
    }

    private boolean tryRewardTask(String userId, String taskCode) {
        String resolvedTaskCode = resolveTaskCode(taskCode);
        TaskDefinition definition = TASK_DEFINITIONS.stream()
                .filter(task -> task.code().equals(baseTaskCode(resolvedTaskCode)))
                .findFirst()
                .orElse(null);
        if (definition == null) {
            return false;
        }
        ensureAccount(userId);
        return pointRepository.completeTask(
                userId,
                resolvedTaskCode,
                definition.title(),
                definition.description(),
                definition.rewardPoints()
        );
    }

    private boolean isTaskCompleted(TaskDefinition task, Set<String> completedCodes) {
        if ("DAILY_LOGIN".equals(task.code())) {
            return completedCodes.contains(dailyTaskCode());
        }
        return completedCodes.contains(task.code());
    }

    private String resolveTaskCode(String taskCode) {
        return "DAILY_LOGIN".equals(taskCode) ? dailyTaskCode() : taskCode;
    }

    private String baseTaskCode(String taskCode) {
        if (taskCode != null && taskCode.startsWith("DAILY_LOGIN_")) {
            return "DAILY_LOGIN";
        }
        return taskCode;
    }

    private String dailyTaskCode() {
        return "DAILY_LOGIN_" + LocalDate.now();
    }

    private List<PointRule> communityRules() {
        return List.of(
                new PointRule("COMMUNITY_LIKE_RECEIVED", "收到点赞", "每收到一个点赞", communityLikeReward, communityDailyLimit),
                new PointRule("COMMUNITY_FAVORITE_RECEIVED", "收到收藏", "每收到一次收藏", communityFavoriteReward, communityDailyLimit),
                new PointRule("COMMUNITY_COMMENT_RECEIVED", "收到评论", "每收到一条评论", communityCommentReward, communityDailyLimit)
        );
    }

    private CommunityReward communityReward(String eventType) {
        return switch (eventType == null ? "" : eventType.toUpperCase()) {
            case "LIKE" -> new CommunityReward(communityLikeReward, "收到社区点赞", "COMMUNITY_LIKE_RECEIVED");
            case "FAVORITE" -> new CommunityReward(communityFavoriteReward, "收到社区收藏", "COMMUNITY_FAVORITE_RECEIVED");
            case "COMMENT" -> new CommunityReward(communityCommentReward, "收到社区评论", "COMMUNITY_COMMENT_RECEIVED");
            default -> throw new IllegalArgumentException("不支持的社区积分事件");
        };
    }

    private void ensureAccount(String userId) {
        pointRepository.ensureAccount(userId, initialBalance);
    }

    private int costOf(String featureCode) {
        return switch (featureCode == null ? "" : featureCode) {
            case "JD_ANALYSIS" -> jdAnalysisCost;
            case "MATCH_ANALYSIS" -> matchAnalysisCost;
            case "RESUME_OPTIMIZATION" -> resumeOptimizationCost;
            case "SKILL_EXTRACTION" -> skillExtractionCost;
            case "PROJECT_OPTIMIZATION" -> projectOptimizationCost;
            case "RESUME_REVIEW" -> resumeReviewCost;
            case "PROFILE_DIAGNOSIS" -> profileDiagnosisCost;
            case "PROFILE_INTRODUCTION" -> profileIntroductionCost;
            case "HELP_ASSISTANT" -> helpAssistantCost;
            case "RELATED_JOBS" -> relatedJobsCost;
            case "RESUME_GENERATION" -> resumeGenerationCost;
            case "RESUME_GUIDANCE" -> resumeGuidanceCost;
            default -> 0;
        };
    }

    private String safeReference(String referenceId) {
        String value = referenceId == null ? "" : referenceId.trim();
        return value.isBlank() ? UUID.randomUUID().toString() : value;
    }

    private record TaskDefinition(String code, String title, String description, int rewardPoints) {
    }

    private record CommunityReward(int points, String description, String sourceCode) {
    }
}

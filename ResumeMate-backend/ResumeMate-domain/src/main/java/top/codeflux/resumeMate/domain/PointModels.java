package top.codeflux.resumeMate.domain;

import java.util.List;

public final class PointModels {

    private PointModels() {
    }

    public record PointAccount(
            int balance,
            int totalEarned,
            int totalSpent
    ) {
    }

    public record PointTask(
            String code,
            String title,
            String description,
            int rewardPoints,
            boolean completed,
            String completedAt
    ) {
    }

    public record PointTransaction(
            String id,
            int amount,
            int balanceAfter,
            String type,
            String description,
            String createdAt
    ) {
    }

    public record PointRule(
            String code,
            String title,
            String description,
            int rewardPoints,
            int dailyLimit
    ) {
    }

    public record PointSummary(
            PointAccount account,
            List<PointTask> tasks,
            List<PointTransaction> transactions,
            List<PointRule> rules
    ) {
    }
}

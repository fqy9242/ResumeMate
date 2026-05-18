package top.codeflux.resumeMate.domain;

import java.util.List;

public record DashboardData(List<DashboardStat> stats, List<QuickAction> quickActions) {
}

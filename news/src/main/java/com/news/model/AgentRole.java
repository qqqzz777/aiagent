package com.news.model;

public enum AgentRole {
    COORDINATOR("协调者", "负责任务分发和全局调度"),
    COLLECTOR("采集者", "负责从各渠道采集新闻和信息"),
    EDITOR("编辑者", "负责内容的润色、校对和优化"),
    ANALYST("分析师", "负责数据分析和趋势洞察"),
    PUBLISHER("发布者", "负责内容的多平台发布和同步");

    private final String displayName;
    private final String description;

    AgentRole(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}

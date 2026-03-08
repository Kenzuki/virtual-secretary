package com.worksphere.secretary.conversation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for conversation orchestration.
 * Controls confidence thresholds used in routing decisions and the number of
 * recent turns included in conversation context passed to NLU and slot-filling.
 */
@Component
@ConfigurationProperties(prefix = "conversation.confidence")
public class ConversationProperties {

    /** Confidence below which the conversation is escalated to a human. Default: 0.3 */
    private double veryLowThreshold = 0.3;

    /** Confidence below which clarification is requested. Default: 0.5 */
    private double lowThreshold = 0.5;

    /** Number of recent turns included in conversation context. Default: 3 */
    private int recentTurnsCount = 3;

    public double getVeryLowThreshold() { return veryLowThreshold; }

    public void setVeryLowThreshold(double veryLowThreshold) {
        if (veryLowThreshold < 0.0 || veryLowThreshold >= 1.0)
            throw new IllegalArgumentException("veryLowThreshold must be in [0.0, 1.0)");
        this.veryLowThreshold = veryLowThreshold;
    }

    public double getLowThreshold() { return lowThreshold; }

    public void setLowThreshold(double lowThreshold) {
        if (lowThreshold <= veryLowThreshold || lowThreshold > 1.0)
            throw new IllegalArgumentException("lowThreshold must be > veryLowThreshold and <= 1.0");
        this.lowThreshold = lowThreshold;
    }

    public int getRecentTurnsCount() { return recentTurnsCount; }

    public void setRecentTurnsCount(int recentTurnsCount) {
        if (recentTurnsCount <= 0)
            throw new IllegalArgumentException("recentTurnsCount must be > 0");
        this.recentTurnsCount = recentTurnsCount;
    }
}

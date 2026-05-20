package com.sportybet.jackpot.api;

public class PublishBetResponse {
    private final String status;
    private final String topic;
    private final String betId;

    public PublishBetResponse(String status, String topic, String betId) {
        this.status = status;
        this.topic = topic;
        this.betId = betId;
    }

    public String getStatus() {
        return status;
    }

    public String getTopic() {
        return topic;
    }

    public String getBetId() {
        return betId;
    }
}

package com.iris.agent.service;

import com.iris.api.document.mq.DocumentReviewMqMessage;

public interface DocumentReviewService {
    void reviewAndComplete(DocumentReviewMqMessage message);
    String reviewDocument(String accessUrl);
}

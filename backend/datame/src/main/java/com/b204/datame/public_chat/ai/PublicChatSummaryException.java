package com.b204.datame.public_chat.ai;

import com.b204.datame.public_chat.domain.PublicChatSummaryFailureCode;

public class PublicChatSummaryException extends RuntimeException {
    private final PublicChatSummaryFailureCode errorCode;

    public PublicChatSummaryException(PublicChatSummaryFailureCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public PublicChatSummaryException(
            PublicChatSummaryFailureCode errorCode,
            String message,
            Throwable cause
    ) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public PublicChatSummaryFailureCode getErrorCode() {
        return errorCode;
    }
}

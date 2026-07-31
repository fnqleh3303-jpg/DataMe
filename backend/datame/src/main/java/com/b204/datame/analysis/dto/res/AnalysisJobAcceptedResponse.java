package com.b204.datame.analysis.dto.res;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AnalysisJobAcceptedResponse {

    private Long jobId;

    public static AnalysisJobAcceptedResponse from(AnalysisJobEntity entity) {
        return new AnalysisJobAcceptedResponse(entity.getId());
    }
}

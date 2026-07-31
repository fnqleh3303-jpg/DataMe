package com.b204.datame.analysis.dto.res;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.domain.JobStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AnalysisJobStatusResponse {

    private JobStatus status;

    public static AnalysisJobStatusResponse from(AnalysisJobEntity entity) {
        return new AnalysisJobStatusResponse(entity.getStatus());
    }
}

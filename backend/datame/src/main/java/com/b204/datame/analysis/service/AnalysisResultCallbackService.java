package com.b204.datame.analysis.service;

import com.b204.datame.analysis.domain.AnalysisJobEntity;
import com.b204.datame.analysis.dto.req.AnalysisResultCallbackRequest;
import com.b204.datame.analysis.event.AnalysisFinishedEvent;
import com.b204.datame.analysis.exception.AnalysisErrorCode;
import com.b204.datame.analysis.exception.AnalysisException;
import com.b204.datame.analysis.repository.AnalysisJobRepository;
import com.b204.datame.profile.dto.req.ProfileCreateCommand;
import com.b204.datame.profile.service.OverallProfileAggregator;
import com.b204.datame.profile.service.ProfileCommandService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisResultCallbackService {

    private final AnalysisJobRepository analysisJobRepository;
    private final ProfileCommandService profileCommandService;
    private final OverallProfileAggregator overallProfileAggregator;
    private final ApplicationEventPublisher eventPublisher;

    // 분석 결과를 프로필로 저장하고 작업을 종료한다.
    // 프로필 저장과 상태 전이를 한 트랜잭션으로 묶어야 둘이 어긋나지 않는다.
    @Transactional
    public void handle(Long jobId, AnalysisResultCallbackRequest request) {
        if (!jobId.equals(request.getJobId())) {
            throw new AnalysisException(AnalysisErrorCode.JOB_ID_MISMATCH);
        }

        AnalysisJobEntity job = analysisJobRepository.findById(jobId)
                .orElseThrow(() -> new AnalysisException(AnalysisErrorCode.JOB_NOT_FOUND));

        // 워커가 결과를 두 번 보내거나 사용자가 이미 취소했을 수 있다.
        // 여기서 막지 않으면 프로필이 두 개 생긴다.
        if (job.getStatus().isTerminal()) {
            log.warn("종료된 작업의 결과 콜백 무시. jobId={}, status={}", jobId, job.getStatus());
            return;
        }

        validateOwnership(job, request);

        Long profileId = profileCommandService.create(toCommand(request));

        // 관계 프로필과 같은 트랜잭션에서 종합 프로필을 만든다.
        // markCompleted() 전에 실행해야, 집계가 실패했을 때 작업이 종료 상태로 굳지 않는다.
        Long overallProfileId = aggregateOverall(jobId, job.getUserId(), profileId);

        warnUnexpectedFields(request);

        job.markCompleted();

        eventPublisher.publishEvent(
                AnalysisFinishedEvent.completed(job.getId(), job.getUserId())
        );

        log.info("분석 결과 반영 완료. jobId={}, profileId={}, overallProfileId={}",
                jobId, profileId, overallProfileId);
    }

    /*
      집계가 실패하면 관계 프로필 저장까지 함께 롤백된다.
      job이 종료 상태가 되지 않으므로 워커 재시도 대상으로 남는다.
      의도한 동작이지만 원인을 놓치지 않도록 롤백 경로를 남긴다.
    */
    private Long aggregateOverall(Long jobId, Long userId, Long profileId) {
        try {
            return overallProfileAggregator.aggregate(userId, profileId);
        } catch (RuntimeException e) {
            log.error("종합 프로필 집계 실패로 분석 결과를 롤백한다. jobId={}, userId={}, profileId={}",
                    jobId, userId, profileId, e);
            throw e;
        }
    }

    // 워커가 다른 작업의 결과를 밀어 넣는 것을 막는다.
    private void validateOwnership(AnalysisJobEntity job, AnalysisResultCallbackRequest request) {
        if (!Objects.equals(job.getUserId(), request.getUserId())) {
            throw new AnalysisException(AnalysisErrorCode.JOB_OWNER_MISMATCH);
        }
        if (!Objects.equals(job.getRelationId(), request.getRelationId())) {
            throw new AnalysisException(AnalysisErrorCode.JOB_RELATION_MISMATCH);
        }
    }

    // 저장하지 않기로 한 값 때문에 프로필 생성을 실패시키지는 않는다. 기록만 남긴다.
    private void warnUnexpectedFields(AnalysisResultCallbackRequest request) {
        if (!Boolean.TRUE.equals(request.getSourceDeleted())) {
            log.warn("워커가 원본 삭제를 보고하지 않았다. jobId={}", request.getJobId());
        }
        if (request.getEncryptedItems() != null && !request.getEncryptedItems().isEmpty()) {
            log.warn("encryptedItems를 저장하지 않고 버린다. jobId={}, size={}",
                    request.getJobId(), request.getEncryptedItems().size());
        }
    }

    // 콜백 형식을 profile 패키지가 알지 않도록 여기서 옮겨 담는다.
    private ProfileCreateCommand toCommand(AnalysisResultCallbackRequest request) {
        AnalysisResultCallbackRequest.Profile profile = request.getProfile();
        AnalysisResultCallbackRequest.AttachmentType attachment = request.getAttachmentType();
        AnalysisResultCallbackRequest.WordAnalysis wordAnalysis = request.getWordAnalysis();

        return new ProfileCreateCommand(
                request.getUserId(),
                request.getRelationId(),
                new ProfileCreateCommand.Spectrum(
                        profile.getConversationType(),
                        profile.getConversationTypeIntro(),
                        profile.getPreferenceEnergy(),
                        profile.getReaction(),
                        profile.getReplySpeed(),
                        profile.getParticipationRate(),
                        profile.getExpression()
                ),
                new ProfileCreateCommand.Attachment(
                        attachment.getAvoidantAttachment(),
                        attachment.getAnxiousAttachment(),
                        attachment.getSecureAttachment()
                ),
                new ProfileCreateCommand.WordHabit(
                        wordAnalysis.getQuestionRate(),
                        wordAnalysis.getEmpathyDayAvg(),
                        wordAnalysis.getLmaoRate(),
                        wordAnalysis.getLolRate(),
                        wordAnalysis.getObservation(),
                        wordAnalysis.getAiAnalysis()
                ),
                request.getWordCount().stream()
                        .map(word -> new ProfileCreateCommand.Word(word.getWord(), word.getCount()))
                        .toList()
        );
    }
}

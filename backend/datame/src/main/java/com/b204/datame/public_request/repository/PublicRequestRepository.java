package com.b204.datame.public_request.repository;

import com.b204.datame.public_request.domain.PublicRequestEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PublicRequestRepository extends JpaRepository<PublicRequestEntity, Long> {
    List<PublicRequestEntity> findByRequester_UserId(Long userId);
    List<PublicRequestEntity> findByApprover_UserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select publicRequest
            from PublicRequestEntity publicRequest
            join fetch publicRequest.personaChat
            left join fetch publicRequest.publicChat
            join fetch publicRequest.requester
            join fetch publicRequest.approver
            where publicRequest.publicRequestId = :requestId
            """)
    Optional<PublicRequestEntity> findByIdForUpdate(@Param("requestId") long requestId);

}

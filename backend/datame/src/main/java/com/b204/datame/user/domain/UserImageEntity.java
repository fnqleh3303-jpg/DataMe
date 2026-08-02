package com.b204.datame.user.domain;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_image")
@Getter
@RequiredArgsConstructor
public class UserImageEntity {

    @Builder
    public UserImageEntity(String imageName, String imagePath, String fileKey, long fileSize) {
        this.imageName = imageName;
        this.imagePath = imagePath;
        this.fileKey = fileKey;
        this.fileSize = fileSize;
    }
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_image_id")
    private Long userImageId;

    // 이름
    @Column(name="image_name")
    private String imageName;

    // 닉네임 미설정 가능
    @Column(name="image_path")
    private String imagePath;

    // social login으로 인한 password nullable
    @Column(name = "file_key")
    private String fileKey;

    @Column(name="file_size")
    private long fileSize;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

}

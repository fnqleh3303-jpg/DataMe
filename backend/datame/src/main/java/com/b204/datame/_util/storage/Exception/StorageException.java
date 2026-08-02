package com.b204.datame._util.storage.Exception;

import com.b204.datame.user.Exception.UserErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public class StorageException extends RuntimeException{
    private final StorageErrorCode errorCode;
}

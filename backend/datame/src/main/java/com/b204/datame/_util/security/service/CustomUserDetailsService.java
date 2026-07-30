package com.b204.datame._util.security.service;

import com.b204.datame.user.Exception.UserErrorCode;
import com.b204.datame.user.Exception.UserExepction;
import com.b204.datame.user.domain.UserEntity;
import com.b204.datame.user.domain.UserPrincipal;
import com.b204.datame.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new UsernameNotFoundException("존재하지 않는 이메일입니다.")
                );

        return UserPrincipal.from(user);
    }
}
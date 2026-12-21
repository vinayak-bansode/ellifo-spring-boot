package com.ellifo.backend.controller;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.dto.ApiResponseDto;
import com.ellifo.backend.repository.UserRepository;
import com.ellifo.backend.service.StandardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;

@RestController
@RequestMapping("/standards")
@RequiredArgsConstructor
public class StandardController {
    private final StandardService standardService;
    private final UserRepository userRepository;

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponseDto<?> list(Authentication auth) {
        User user = currentUser(auth);
        Integer yearId = user.getOrganization().getCurrentAcademicYear() == null
                ? null : user.getOrganization().getCurrentAcademicYear().getId();
        return standardService.list(user.getOrganization().getId(), yearId);
    }

    @PostMapping
    @Transactional
    public ApiResponseDto<?> create(Authentication auth, @RequestBody Map<String, Object> request) {
        User user = currentUser(auth);
        Integer yearId = user.getOrganization().getCurrentAcademicYear() == null
                ? null : user.getOrganization().getCurrentAcademicYear().getId();
        return standardService.create(user.getOrganization().getId(), yearId, request);
    }

    @PutMapping("/{id}")
    @Transactional
    public ApiResponseDto<?> update(Authentication auth, @PathVariable Integer id,
                                      @RequestBody Map<String, Object> request) {
        User user = currentUser(auth);
        return standardService.update(user.getOrganization().getId(), id, request);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ApiResponseDto<?> delete(Authentication auth, @PathVariable Integer id) {
        User user = currentUser(auth);
        return standardService.delete(user.getOrganization().getId(), id);
    }

    private User currentUser(Authentication auth) {
        return userRepository.findById(Integer.valueOf(auth.getName())).orElseThrow();
    }
}

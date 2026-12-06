package com.dokit.auth.dto;

import com.dokit.auth.entity.Role;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class UserResponse {
    private UUID id;
    private String email;
    private String fullName;
    private Role role;
    private LocalDateTime createdAt;
}

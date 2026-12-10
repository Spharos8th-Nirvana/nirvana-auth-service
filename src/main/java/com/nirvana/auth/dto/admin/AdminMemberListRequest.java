package com.nirvana.auth.dto.admin;

import com.nirvana.auth.domain.SocialProvider;
import com.nirvana.auth.domain.UserAccount;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;

@ParameterObject
public record AdminMemberListRequest(@Size(max = 255) String email, UserAccount.SignupType signupType,
                                     SocialProvider socialProvider, AdminMemberStatus status,
                                     AdminMemberType memberType, @Min(0) Integer page,
                                     @Min(1) @Max(100) Integer size) {
    public AdminMemberListRequest {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
        email = email == null ? "" : email.strip();
    }
}

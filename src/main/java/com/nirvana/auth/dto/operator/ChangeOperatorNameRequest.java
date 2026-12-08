package com.nirvana.auth.dto.operator;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nirvana.auth.dto.NamePolicy;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 운영자 이름 변경 요청 (AUTH-106). 앞뒤 공백을 뺀 값을 AUTH-96 공통 규칙으로 검증한다. */
public record ChangeOperatorNameRequest(
        @NotBlank @Size(max = 100) String name
) {
    @JsonIgnore
    @AssertTrue(message = NamePolicy.COMMON_MESSAGE)
    public boolean isNameValid() {
        return NamePolicy.matchesCommonRule(name == null ? null : name.strip());
    }
}

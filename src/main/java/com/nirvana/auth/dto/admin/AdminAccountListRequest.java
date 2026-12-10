package com.nirvana.auth.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springdoc.core.annotations.ParameterObject;

@ParameterObject
public record AdminAccountListRequest(@Min(0) Integer page, @Min(1) @Max(100) Integer size) {
    public AdminAccountListRequest {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}

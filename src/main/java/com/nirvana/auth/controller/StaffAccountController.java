package com.nirvana.auth.controller;

import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.staff.CreateStaffAccountCommand;
import com.nirvana.auth.dto.staff.CreateStaffAccountRequest;
import com.nirvana.auth.dto.staff.CreateStaffAccountResponse;
import com.nirvana.auth.service.StaffAccountService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Member가 부르는 직원 계정 내부 API. 내부망에서 서비스 토큰으로 인증한다. */
@RestController
@RequiredArgsConstructor
public class StaffAccountController implements StaffAccountApi {
    private final StaffAccountService staffAccounts;

    @Override
    @PostMapping(path = "/internal/operators/staff", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreateStaffAccountResponse> create(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                          @Valid @RequestBody CreateStaffAccountRequest request) {
        var command = new CreateStaffAccountCommand(idempotencyKey, request.email(), request.password(),
                request.name());
        return ApiResponse.ok(CreateStaffAccountResponse.from(staffAccounts.create(command)));
    }

    @Override
    @DeleteMapping("/internal/operators/staff/{operatorUuid}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("operatorUuid") UUID operatorUuid) {
        staffAccounts.delete(operatorUuid.toString());
    }
}

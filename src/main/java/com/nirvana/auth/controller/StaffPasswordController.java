package com.nirvana.auth.controller;

import com.nirvana.auth.dto.staff.ResetStaffPasswordRequest;
import com.nirvana.auth.service.StaffAccountService;
import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequireAccountType(AccountType.OPERATOR)
@RestController
@RequiredArgsConstructor
public class StaffPasswordController implements StaffPasswordApi {
    private final StaffAccountService staffAccounts;

    @Override
    @PutMapping("/api/v1/auth/operators/staff/{operatorUuid}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Parameter(hidden = true) @LoginAccount CurrentAccount operator,
                              @PathVariable("operatorUuid") UUID operatorUuid,
                              @Valid @RequestBody ResetStaffPasswordRequest request) {
        staffAccounts.resetPassword(operator.accountId().toString(), operatorUuid.toString(), request.newPassword());
    }
}

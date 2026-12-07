package com.nirvana.auth.controller;

import com.nirvana.internalauth.AccountType;
import com.nirvana.internalauth.LoginAccount;
import com.nirvana.internalauth.RequireAccountType;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nirvana.internalauth.CurrentAccount;
import com.nirvana.auth.dto.ApiResponse;
import com.nirvana.auth.dto.account.ChangeMarketingConsentRequest;
import com.nirvana.auth.dto.account.MarketingConsentResponse;
import com.nirvana.auth.service.MarketingConsentService;

import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RequireAccountType(AccountType.USER)
@RestController
@RequiredArgsConstructor
@RequestMapping(path = "/api/v1/auth/me/marketing-consents", produces = MediaType.APPLICATION_JSON_VALUE)
public class MarketingConsentController implements MarketingConsentApi {

    private final MarketingConsentService marketingConsentService;

    @Override
    @GetMapping
    public ApiResponse<MarketingConsentResponse> get(@Parameter(hidden = true) @LoginAccount CurrentAccount user) {
        return ApiResponse.ok(marketingConsentService.get(user.accountId().toString()));
    }

    @Override
    @PatchMapping
    public ApiResponse<MarketingConsentResponse> change(@Parameter(hidden = true) @LoginAccount CurrentAccount user,
                                                        @Valid @RequestBody ChangeMarketingConsentRequest request) {
        return ApiResponse.ok(marketingConsentService.change(user.accountId().toString(), request.emailAllowed(),
                request.smsAllowed()));
    }
}

package com.nirvana.auth.service;

public interface WithdrawalCompletionGateway {
    boolean isEligible(String uuid);

    void anonymizeProfile(String uuid);
}

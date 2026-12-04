package com.nirvana.auth.exception;

/** 탈퇴 완료 처리가 어느 단계에서 멈췄는지 스케줄러 로그에 남기기 위한 예외. 계정은 WITHDRAWN_PENDING으로 남아 다음 실행 때 다시 처리한다. */
public class WithdrawalCompletionException extends RuntimeException {
    private final Step step;

    public WithdrawalCompletionException(Step step, RuntimeException cause) {
        super("Withdrawal completion failed at " + step, cause);
        this.step = step;
    }

    public Step step() {
        return step;
    }

    public enum Step {
        BOOKING_ELIGIBILITY, MEMBER_ANONYMIZATION, ACCOUNT_CLEANUP, SESSION_REVOCATION
    }
}

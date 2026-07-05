package com.payintel.common.dto;

/**
 * Minimal merchant view shared across services. Fleshed out in later phases
 * (onboarding status, KYC status, MCC, risk score).
 */
public record MerchantDto(
        String mid,
        String name,
        String category,
        String onboardingStatus,
        Integer riskScore
) {
}

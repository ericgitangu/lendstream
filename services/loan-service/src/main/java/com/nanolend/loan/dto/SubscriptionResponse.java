package com.nanolend.loan.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionResponse {

    private String customerNumber;
    private String fullName;
    private Boolean isSubscribed;
    private String kycStatus;
}

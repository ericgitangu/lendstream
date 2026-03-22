package com.nanolend.loan.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @Column(name = "customer_number")
    private String customerNumber;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "email")
    private String email;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "national_id")
    private String nationalId;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "is_subscribed")
    @Builder.Default
    private Boolean isSubscribed = false;

    @Column(name = "created_at")
    private Instant createdAt;
}

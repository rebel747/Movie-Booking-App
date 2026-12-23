package com.scaler.bookMyShow.Model;

import com.scaler.bookMyShow.Model.ENUMS.PaymentGateway;
import com.scaler.bookMyShow.Model.ENUMS.PaymentMode;
import com.scaler.bookMyShow.Model.ENUMS.PaymentStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
@Getter
@Setter
@Entity

public class Payment extends BaseEntity{
    private Double amount;
    private Date paymentDate;
    @Enumerated(value = EnumType.STRING)
    private PaymentGateway paymentGateway;

    @Enumerated(value = EnumType.STRING)
    private PaymentStatus paymentStatus;

    @Enumerated(value = EnumType.STRING)
    private PaymentMode paymentMode;

    private String refNumber;

}

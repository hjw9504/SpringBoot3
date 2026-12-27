package com.example.jdkproject.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "tb_bad_ip")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BadIpVo {

    @Id
    @Column(name = "ip", length = 20)
    private String ip;

    @Column(name = "memo")
    private String memo;

    @Column(name = "reg_date")
    private LocalDateTime regDate;

    public BadIpVo(String ip, String memo) {
        this.ip = ip;
        this.memo = memo;
        this.regDate = LocalDateTime.now();
    }
}

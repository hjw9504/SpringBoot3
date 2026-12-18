package com.example.jdkproject.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Getter
@Entity
@Table(name = "tb_my_career")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MyCareerVo {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(columnDefinition = "int unsigned")
    private Long id;

    @Column(name = "member_id", updatable = false)
    private String memberId;
    private String title;
    @Column(length = 100)
    private String status;
    private String link;
    @Column(length = 500)
    private String memo;
    @Column(name = "end_date")
    private String endDate;
    @Column(name = "register_time", updatable = false)
    private String registerTime;
    @Column(name = "mod_time")
    private String modTime;

    public MyCareerVo(String memberId, String title, String status, String link, String memo, String endDate) {
        this.memberId = memberId;
        update(title, status, link, memo, endDate);
        this.registerTime = this.modTime;
    }

    public void update(String title, String status, String link, String memo, String endDate) {
        this.title = title;
        this.status = status;
        this.link = link;
        this.memo = memo;
        this.endDate = endDate;
        this.modTime = LocalDateTime.now().format(TIME_FORMAT);
    }
}

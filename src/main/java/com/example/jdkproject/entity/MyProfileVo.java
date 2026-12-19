package com.example.jdkproject.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Getter
@Entity
@Table(name = "tb_profile")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MyProfileVo {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(columnDefinition = "int unsigned")
    private Long id;

    @Column(name = "member_id", updatable = false)
    private String memberId;
    private String title;
    private String status;
    private String type;
    @Column(columnDefinition = "text")
    private String body;
    @Column(name = "register_time", updatable = false)
    private String registerTime;
    @Column(name = "mod_time")
    private String modTime;

    public MyProfileVo(String memberId, String title, String status, String type, String body) {
        this.memberId = memberId;
        update(title, status, type, body);
        this.registerTime = this.modTime;
    }

    public void update(String title, String status, String type, String body) {
        this.title = title;
        this.status = status;
        this.type = type;
        this.body = body;
        this.modTime = LocalDateTime.now().format(TIME_FORMAT);
    }
}

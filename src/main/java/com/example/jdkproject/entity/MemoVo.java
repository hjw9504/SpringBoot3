package com.example.jdkproject.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Getter
@Entity
@Table(name = "tb_memo")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemoVo {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(columnDefinition = "int unsigned")
    private Long id;

    @Column(name = "member_id", updatable = false)
    private String memberId;
    private String title;
    private String category;
    private String body;
    @Column(name = "register_time", updatable = false)
    private String registerTime;
    @Column(name = "mod_time")
    private String modTime;

    public MemoVo(String memberId, String title, String category, String body) {
        this.memberId = memberId;
        update(title, category, body);
        this.registerTime = this.modTime;
    }

    public void update(String title, String category, String body) {
        this.title = title;
        this.category = category;
        this.body = body;
        this.modTime = LocalDateTime.now().format(TIME_FORMAT);
    }
}

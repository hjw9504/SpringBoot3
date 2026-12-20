package com.example.jdkproject.service;

import com.example.jdkproject.controller.PasswordRecoveryController;
import com.example.jdkproject.entity.MemberVo;
import com.example.jdkproject.exception.CommonErrorException;
import com.example.jdkproject.repository.MemberRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordRecoveryTests {
    private final MemberRepository members = mock(MemberRepository.class);
    private final UserService users = mock(UserService.class);
    private final EmailService mail = mock(EmailService.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final PasswordRecoveryService recovery = new PasswordRecoveryService(members, users, mail, redis);
    private final MemberVo member = MemberVo.builder().memberId("m").email("stored").build();

    @Test
    void unknownAccountOrWrongAddressDoesNotSendMail() {
        assertThrows(CommonErrorException.class, () -> recovery.send("unknown", "user@example.org"));
        when(members.findUserByUserId("me")).thenReturn(member);
        when(redis.execute(any(RedisScript.class), anyList())).thenReturn(1L);
        when(users.recoveryEmail(member)).thenReturn("user@example.org");
        assertThrows(CommonErrorException.class, () -> recovery.send("me", "wrong@example.org"));
        verifyNoInteractions(mail);
    }

    @Test
    void onlyRegisteredAddressReceivesCodeAndOnlyAcceptedTicketChangesPassword() {
        ValueOperations<String,String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(redis.execute(any(RedisScript.class), anyList())).thenReturn(1L);
        when(members.findUserByUserId("me")).thenReturn(member);
        when(users.recoveryEmail(member)).thenReturn("User@example.org");
        String ticket = recovery.send("me", "user@example.org");
        verify(mail).sendRecoveryCode(eq("User@example.org"), matches("[0-9]{8}"));
        verify(ops).set(eq("recovery:m"), startsWith(ticket + ":"), eq(Duration.ofMinutes(10)));
        when(redis.execute(any(RedisScript.class), eq(List.of("recovery:m", "recovery:m:tries:" + ticket)),
                eq(ticket), eq("12345678:stored"))).thenReturn(1L, 1L, 0L);
        assertThrows(CommonErrorException.class, () -> recovery.reset("me","other@example.org", ticket,"12345678","new-pass"));
        recovery.reset("me","user@example.org",ticket,"12345678","new-pass");
        assertThrows(CommonErrorException.class, () -> recovery.reset("me","user@example.org",ticket,"12345678","new-pass"));
        verify(users).resetPassword(member,"new-pass");
    }

    @Test
    void legacyIdAndPasswordAloneAreRejected() throws Exception {
        var controller = new PasswordRecoveryController(recovery);
        var mapper = new ObjectMapper().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        var mvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper)).build();
        mvc.perform(post("/user/reset/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"user_id\":\"me\",\"new_user_pw\":\"new-pass\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(members);
        mvc.perform(post("/user/reset/password").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"user_id":"me","email":"user@example.org","new_user_pw":"new-pass",
                         "auth_code":"00001234","ticket":"aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"}
                        """))
                .andExpect(status().isBadRequest());
        verify(members).findUserByUserId("me");
    }
}

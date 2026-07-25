package com.jkuat.maildelivery.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsService {

    @Value("${africastalking.api.key}")
    private String apiKey;

    @Value("${africastalking.username}")
    private String username;

    private final RestTemplate restTemplate;

    public void sendSms(String phoneNumber, String message) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.set("apiKey", apiKey);
            headers.set("Accept", "application/json");

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("username", username);
            body.add("to", phoneNumber);
            body.add("message", message);

            HttpEntity<MultiValueMap<String, String>> request = 
                new HttpEntity<>(body, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                "https://api.africastalking.com/version1/messaging",
                request,
                String.class
            );

            log.info("SMS sent to {} for message length {}", phoneNumber, message.length());
            log.debug("SMS response: {}", response.getBody());

        } catch (Exception e) {
            log.error("SMS sending failed to {}: {}", phoneNumber, e.getMessage(), e);
            throw e;
        }
    }
}
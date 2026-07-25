package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import com.jkuat.maildelivery.repository.UserRepository;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.OtpService;
import com.jkuat.maildelivery.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DeliveryItemService deliveryItemService;

    @MockBean
    private UserService userService;

    @MockBean
    private CustodyTransferRepository custodyTransferRepository;

    @MockBean
    private OtpService otpService;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        User mockUser = new User();
        mockUser.setFullName("Admin");
        mockUser.setEmail("admin@example.com");
        mockUser.setRole(User.Role.REGISTRY_STAFF);

        when(userService.findByEmail(anyString())).thenReturn(Optional.of(mockUser));
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(mockUser));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "REGISTRY_STAFF")
    void testDispatchEndpointLoads() throws Exception {
        mockMvc.perform(get("/dispatch"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "REGISTRY_STAFF")
    void testCustodyEndpointLoads() throws Exception {
        mockMvc.perform(get("/custody"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "REGISTRY_STAFF")
    void testReportsEndpointLoads() throws Exception {
        mockMvc.perform(get("/reports"))
                .andExpect(status().isOk());
    }
}

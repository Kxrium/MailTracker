package com.jkuat.maildelivery.config;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.UserRepository;
import com.jkuat.maildelivery.service.DeliveryItemService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private UserService userService;

    @MockBean
    private DeliveryItemService deliveryItemService; // To allow context load

    @BeforeEach
    void setUp() {
        User mockUser = new User();
        mockUser.setFullName("Test User");
        mockUser.setEmail("user");
        when(userService.findByEmail(anyString())).thenReturn(Optional.of(mockUser));
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(mockUser));
    }

    @Test
    void unauthenticatedUsers_areRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    @WithMockUser(roles = "REGISTRY_STAFF")
    void registryStaff_canAccessDashboard() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "RECIPIENT_STAFF")
    void recipientStaff_cannotAccessDashboard() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection()); // AccessDeniedHandler redirects
    }

    @Test
    @WithMockUser(roles = "COURIER")
    void courier_canAccessStatusPage() throws Exception {
        mockMvc.perform(get("/status"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "RECIPIENT")
    void recipient_cannotAccessAnyAppPage() throws Exception {
        mockMvc.perform(get("/status"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "REGISTRY_STAFF")
    void registryStaff_canAccessOtpPage() throws Exception {
        mockMvc.perform(get("/otp"))
                .andExpect(status().isOk());
    }
}

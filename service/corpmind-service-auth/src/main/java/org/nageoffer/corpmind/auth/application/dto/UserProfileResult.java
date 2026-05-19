package org.nageoffer.corpmind.auth.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileResult {

    Long id;

    String username;

    @JsonProperty("display_name")
    String displayName;

    String email;

    @JsonProperty("avatar_url")
    String avatarUrl;

    @JsonProperty("domain_id")
    Long domainId;

    List<String> roles;

    @JsonProperty("created_at")
    Instant createdAt;
}

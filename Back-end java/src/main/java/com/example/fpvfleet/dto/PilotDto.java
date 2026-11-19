package com.example.fpvfleet.dto;

import com.example.fpvfleet.aop.EmailMasker;
import com.example.fpvfleet.aop.Identifiable;
import com.example.fpvfleet.aop.Maskable;
import lombok.Data;

@Data
public class PilotDto implements Identifiable, Maskable<PilotDto> {
    private Long id;
    private String username;
    private String email;
    private String role;

    @Override
    public PilotDto masked() {
        PilotDto copy = new PilotDto();
        copy.setId(id);
        copy.setUsername(username);
        copy.setEmail(EmailMasker.mask(email));
        copy.setRole(role);
        return copy;
    }
}

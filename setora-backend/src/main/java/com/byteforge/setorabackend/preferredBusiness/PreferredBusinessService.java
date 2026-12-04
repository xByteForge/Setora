package com.byteforge.setorabackend.preferredBusiness;

import com.byteforge.setorabackend.business.mapper.BusinessMapper;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.preferredBusiness.dtos.PreferredBusinessResponseDto;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PreferredBusinessService {

    private static final String ALREADY_PREFERRED = "Business is already in your preferred businesses";

    private final PreferredBusinessRepository preferredBusinessRepository;
    private final BusinessService businessService;
    private final UserService userService;
    private final BusinessMapper businessMapper;

    @Transactional(readOnly = true)
    public List<PreferredBusinessResponseDto> getPreferredBusinesses(int userId) {
        return preferredBusinessRepository.findByUser_IdOrderByIdDesc(userId).stream()
                .map(this::toResponseDto)
                .toList();
    }

    @Transactional
    public PreferredBusinessResponseDto addPreferredBusiness(int userId, int businessId) {
        User user = userService.findActiveUserById(userId);
        Business business = businessService.findById(businessId);

        if (preferredBusinessRepository.existsByUser_IdAndBusiness_Id(userId, businessId)) {
            throw new DataConflictException(ALREADY_PREFERRED);
        }

        PreferredBusiness preferredBusiness = new PreferredBusiness();
        preferredBusiness.setUser(user);
        preferredBusiness.setBusiness(business);

        try {
            return toResponseDto(preferredBusinessRepository.saveAndFlush(preferredBusiness));
        } catch (DataIntegrityViolationException e) {
            // two requests for the same business at the same time
            throw new DataConflictException(ALREADY_PREFERRED, e);
        }
    }

    @Transactional
    public void removePreferredBusiness(int userId, int businessId) {
        PreferredBusiness preferredBusiness = preferredBusinessRepository
                .findByUser_IdAndBusiness_Id(userId, businessId)
                .orElseThrow(() -> new EntityNotFoundException("Business is not in your preferred businesses"));

        preferredBusinessRepository.delete(preferredBusiness);
    }

    private PreferredBusinessResponseDto toResponseDto(PreferredBusiness preferredBusiness) {
        return new PreferredBusinessResponseDto(
                preferredBusiness.getId(), businessMapper.toResponseDto(preferredBusiness.getBusiness()));
    }
}

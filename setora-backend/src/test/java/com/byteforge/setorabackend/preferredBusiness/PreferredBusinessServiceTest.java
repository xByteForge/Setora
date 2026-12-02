
package com.byteforge.setorabackend.preferredBusiness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.business.mapper.BusinessMapper;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.business.dtos.BusinessResponseDto;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.preferredBusiness.dtos.PreferredBusinessResponseDto;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class PreferredBusinessServiceTest {

    @Mock
    private PreferredBusinessRepository preferredBusinessRepository;

    @Mock
    private BusinessService businessService;

    @Mock
    private UserService userService;

    @Mock
    private BusinessMapper businessMapper;

    @InjectMocks
    private PreferredBusinessService preferredBusinessService;

    private User user;
    private Business business;
    private BusinessResponseDto businessResponseDto;

    @BeforeEach
    void setUp() {
        user = new User();
        business = new Business();
        businessResponseDto = mock(BusinessResponseDto.class);
    }

    // GET PREFERRED BUSINESSES

    @Test
    void getPreferredBusinesses_withExistingBusinesses_returnsMappedResults() {
        PreferredBusiness first = new PreferredBusiness();
        first.setId(1);
        first.setBusiness(business);

        Business anotherBusiness = new Business();

        PreferredBusiness second = new PreferredBusiness();
        second.setId(2);
        second.setBusiness(anotherBusiness);

        BusinessResponseDto anotherBusinessDto = mock(BusinessResponseDto.class);

        when(preferredBusinessRepository.findByUser_IdOrderByIdDesc(10))
                .thenReturn(List.of(first, second));

        when(businessMapper.toResponseDto(business))
                .thenReturn(businessResponseDto);
        when(businessMapper.toResponseDto(anotherBusiness))
                .thenReturn(anotherBusinessDto);

        List<PreferredBusinessResponseDto> result =
                preferredBusinessService.getPreferredBusinesses(10);

        assertEquals(2, result.size());
        assertEquals(1, result.get(0).id());
        assertEquals(2, result.get(1).id());

        assertSame(businessResponseDto, result.get(0).business());
        assertSame(anotherBusinessDto, result.get(1).business());

        verify(businessMapper).toResponseDto(business);
        verify(businessMapper).toResponseDto(anotherBusiness);
    }

    @Test
    void getPreferredBusinesses_withNoBusinesses_returnsEmptyList() {
        when(preferredBusinessRepository.findByUser_IdOrderByIdDesc(10))
                .thenReturn(List.of());

        List<PreferredBusinessResponseDto> result =
                preferredBusinessService.getPreferredBusinesses(10);

        assertTrue(result.isEmpty());

        verifyNoInteractions(businessMapper);
    }

    // ADD PREFERRED BUSINESS

    @Test
    void addPreferredBusiness_withValidData_savesAndReturnsMappedResult() {
        when(userService.findActiveUserById(10)).thenReturn(user);
        when(businessService.findById(20)).thenReturn(business);
        when(preferredBusinessRepository.existsByUser_IdAndBusiness_Id(10, 20))
                .thenReturn(false);
        when(businessMapper.toResponseDto(business))
                .thenReturn(businessResponseDto);

        when(preferredBusinessRepository.saveAndFlush(any(PreferredBusiness.class)))
                .thenAnswer(invocation -> {
                    PreferredBusiness saved = invocation.getArgument(0);
                    saved.setId(1);
                    return saved;
                });

        PreferredBusinessResponseDto result =
                preferredBusinessService.addPreferredBusiness(10, 20);

        assertNotNull(result);
        assertEquals(1, result.id());
        assertSame(businessResponseDto, result.business());

        ArgumentCaptor<PreferredBusiness> captor =
                ArgumentCaptor.forClass(PreferredBusiness.class);

        verify(preferredBusinessRepository).saveAndFlush(captor.capture());

        PreferredBusiness saved = captor.getValue();

        assertSame(user, saved.getUser());
        assertSame(business, saved.getBusiness());

        verify(userService).findActiveUserById(10);
        verify(businessService).findById(20);
        verify(preferredBusinessRepository)
                .existsByUser_IdAndBusiness_Id(10, 20);
    }

    @Test
    void addPreferredBusiness_whenAlreadyPreferred_throwsDataConflictException() {
        when(userService.findActiveUserById(10)).thenReturn(user);
        when(businessService.findById(20)).thenReturn(business);
        when(preferredBusinessRepository.existsByUser_IdAndBusiness_Id(10, 20))
                .thenReturn(true);

        assertThrows(
                DataConflictException.class,
                () -> preferredBusinessService.addPreferredBusiness(10, 20));

        verify(preferredBusinessRepository, never())
                .saveAndFlush(any(PreferredBusiness.class));

        verifyNoInteractions(businessMapper);
    }

    @Test
    void addPreferredBusiness_whenConcurrentDuplicateOccurs_throwsDataConflictException() {
        when(userService.findActiveUserById(10)).thenReturn(user);
        when(businessService.findById(20)).thenReturn(business);
        when(preferredBusinessRepository.existsByUser_IdAndBusiness_Id(10, 20))
                .thenReturn(false);

        when(preferredBusinessRepository.saveAndFlush(any(PreferredBusiness.class)))
                .thenThrow(new DataIntegrityViolationException("Unique constraint violation"));

        DataConflictException exception = assertThrows(
                DataConflictException.class,
                () -> preferredBusinessService.addPreferredBusiness(10, 20));

        assertInstanceOf(DataIntegrityViolationException.class, exception.getCause());

        verify(preferredBusinessRepository).saveAndFlush(any(PreferredBusiness.class));
        verifyNoInteractions(businessMapper);
    }

    @Test
    void addPreferredBusiness_whenUserDoesNotExist_propagatesEntityNotFoundException() {
        EntityNotFoundException expected = new EntityNotFoundException("User not found");

        when(userService.findActiveUserById(10)).thenThrow(expected);

        EntityNotFoundException actual = assertThrows(
                EntityNotFoundException.class,
                () -> preferredBusinessService.addPreferredBusiness(10, 20));

        assertSame(expected, actual);

        verifyNoInteractions(businessService, businessMapper);
        verifyNoInteractions(preferredBusinessRepository);
    }

    @Test
    void addPreferredBusiness_whenBusinessDoesNotExist_propagatesEntityNotFoundException() {
        EntityNotFoundException expected = new EntityNotFoundException("Business not found");

        when(userService.findActiveUserById(10)).thenReturn(user);
        when(businessService.findById(20)).thenThrow(expected);

        EntityNotFoundException actual = assertThrows(
                EntityNotFoundException.class,
                () -> preferredBusinessService.addPreferredBusiness(10, 20));

        assertSame(expected, actual);

        verifyNoInteractions(businessMapper);
        verify(preferredBusinessRepository, never())
                .saveAndFlush(any(PreferredBusiness.class));
    }

    // REMOVE PREFERRED BUSINESS

    @Test
    void removePreferredBusiness_whenBusinessIsPreferred_deletesPreferredBusiness() {
        PreferredBusiness preferredBusiness = new PreferredBusiness();
        preferredBusiness.setId(1);
        preferredBusiness.setUser(user);
        preferredBusiness.setBusiness(business);

        when(preferredBusinessRepository.findByUser_IdAndBusiness_Id(10, 20))
                .thenReturn(Optional.of(preferredBusiness));

        preferredBusinessService.removePreferredBusiness(10, 20);

        verify(preferredBusinessRepository)
                .findByUser_IdAndBusiness_Id(10, 20);

        verify(preferredBusinessRepository).delete(preferredBusiness);
    }

    @Test
    void removePreferredBusiness_whenBusinessIsNotPreferred_throwsEntityNotFoundException() {
        when(preferredBusinessRepository.findByUser_IdAndBusiness_Id(10, 20))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> preferredBusinessService.removePreferredBusiness(10, 20));

        assertEquals(
                "Business is not in your preferred businesses",
                exception.getMessage());

        verify(preferredBusinessRepository, never()).delete(any());
    }
}

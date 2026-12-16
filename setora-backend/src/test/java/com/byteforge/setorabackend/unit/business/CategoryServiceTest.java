package com.byteforge.setorabackend.unit.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.byteforge.setorabackend.business.dtos.CategoryDto;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.repository.CategoryRepository;
import com.byteforge.setorabackend.business.service.CategoryService;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService categoryService;

    // getAllCategories
    @Test
    void getAllCategories_whenCategoriesExist_queriesSortedByNameAscAndReturnsDtos() {
        Sort expectedSort = Sort.by(Sort.Direction.ASC, "name");
        Category c1 = createCategory(1, "Barbershop");
        Category c2 = createCategory(2, "Hair Salon");

        when(categoryRepository.findAll(expectedSort)).thenReturn(List.of(c1, c2));

        List<CategoryDto> result = categoryService.getAllCategories();

        assertThat(result).containsExactly(new CategoryDto(1, "Barbershop"), new CategoryDto(2, "Hair Salon"));
        verify(categoryRepository).findAll(expectedSort);
    }

    @Test
    void getAllCategories_whenNoCategoriesExist_returnsEmptyList() {
        Sort expectedSort = Sort.by(Sort.Direction.ASC, "name");
        when(categoryRepository.findAll(expectedSort)).thenReturn(List.of());

        List<CategoryDto> result = categoryService.getAllCategories();

        assertThat(result).isEmpty();
        verify(categoryRepository).findAll(expectedSort);
    }

    // existsById
    @Test
    void existsById_whenCategoryExists_doesNotThrow() {
        when(categoryRepository.existsById(1)).thenReturn(true);

        assertThatCode(() -> categoryService.existsById(1)).doesNotThrowAnyException();

        verify(categoryRepository).existsById(1);
    }

    @Test
    void existsById_whenCategoryDoesNotExist_throwsEntityNotFoundException() {
        when(categoryRepository.existsById(99)).thenReturn(false);

        assertThatThrownBy(() -> categoryService.existsById(99))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Category not found.");

        verify(categoryRepository).existsById(99);
    }

    // findById
    @Test
    void findById_whenCategoryExists_returnsCategory() {
        Category category = createCategory(1, "Barbershop");
        when(categoryRepository.findById(1)).thenReturn(Optional.of(category));

        Category result = categoryService.findById(1);

        assertThat(result).isSameAs(category);
        verify(categoryRepository).findById(1);
    }

    @Test
    void findById_whenCategoryDoesNotExist_throwsEntityNotFoundException() {
        when(categoryRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.findById(99))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessage("Category not found.");

        verify(categoryRepository).findById(99);
    }

    // helpers
    private Category createCategory(int id, String name) {
        Category category = new Category();
        category.setId(id);
        category.setName(name);
        return category;
    }
}

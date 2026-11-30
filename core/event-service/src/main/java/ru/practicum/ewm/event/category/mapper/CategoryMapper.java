package ru.practicum.ewm.event.category.mapper;

import ru.practicum.ewm.event.category.dto.CategoryDto;
import ru.practicum.ewm.event.category.dto.NewCategoryDto;
import ru.practicum.ewm.event.category.model.Category;

public class CategoryMapper {

    public static CategoryDto toCategoryDto(Category category) {
        if (category == null) {
            return null;
        }

        return CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .build();
    }

    public static Category toEntity(NewCategoryDto dto) {
        if (dto == null) {
            return null;
        }

        return Category.builder()
                .name(dto.getName())
                .build();
    }
}

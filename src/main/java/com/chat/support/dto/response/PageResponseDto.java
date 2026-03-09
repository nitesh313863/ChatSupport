package com.chat.support.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Paginated response wrapper")
public class PageResponseDto<T> {
    
    @Schema(description = "List of items for current page", example = "[...]")
    private List<T> content;
    
    @Schema(description = "Current page number (0-indexed)", example = "0")
    private int pageNumber;
    
    @Schema(description = "Number of items per page", example = "20")
    private int pageSize;
    
    @Schema(description = "Total number of elements", example = "150")
    private long totalElements;
    
    @Schema(description = "Total number of pages", example = "8")
    private int totalPages;
    
    @Schema(description = "Indicates if this is the first page", example = "true")
    private boolean isFirst;
    
    @Schema(description = "Indicates if this is the last page", example = "false")
    private boolean isLast;
    
    @Schema(description = "Indicates if there is a next page", example = "true")
    private boolean hasNext;
    
    @Schema(description = "Indicates if there is a previous page", example = "false")
    private boolean hasPrevious;
}

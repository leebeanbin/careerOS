package com.careeros.domain.taxonomy.controller;

import com.careeros.domain.taxonomy.dto.TaxonomyDto;
import com.careeros.domain.taxonomy.service.TaxonomyService;
import com.careeros.global.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/taxonomy")
@RequiredArgsConstructor
public class TaxonomyController {

    private final TaxonomyService taxonomyService;

    @GetMapping("/skills")
    public ResponseEntity<ApiResponse<List<TaxonomyDto.SkillItem>>> listSkills() {
        return ResponseEntity.ok(ApiResponse.success(taxonomyService.listSkills(), "스킬 목록 조회가 완료되었습니다."));
    }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<TaxonomyDto.RoleCategoryItem>>> listRoles() {
        return ResponseEntity.ok(ApiResponse.success(taxonomyService.listRoles(), "역할 목록 조회가 완료되었습니다."));
    }
}

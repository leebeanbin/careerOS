package com.careeros.domain.taxonomy.service;

import com.careeros.domain.taxonomy.dto.TaxonomyDto;
import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.RoleTaxonomyRepository;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaxonomyServiceImpl implements TaxonomyService {

    private final SkillTaxonomyRepository skillTaxonomyRepository;
    private final RoleTaxonomyRepository roleTaxonomyRepository;

    @Override
    @Cacheable("skillTaxonomyAll")
    public List<TaxonomyDto.SkillItem> listSkills() {
        return skillTaxonomyRepository.findAll().stream()
                .map(TaxonomyDto.SkillItem::from)
                .toList();
    }

    @Override
    @Cacheable("roleTaxonomyAll")
    public List<TaxonomyDto.RoleCategoryItem> listRoles() {
        return roleTaxonomyRepository.findAll().stream()
                .map(TaxonomyDto.RoleCategoryItem::from)
                .toList();
    }

    @Override
    public Optional<SkillTaxonomy> findSkillByAlias(String rawName) {
        return skillTaxonomyRepository.findByAliasIgnoreCase(rawName);
    }
}

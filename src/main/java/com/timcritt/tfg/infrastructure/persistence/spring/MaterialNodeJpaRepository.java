package com.timcritt.tfg.infrastructure.persistence.spring;

import com.timcritt.tfg.domain.model.MaterialNodeKind;
import com.timcritt.tfg.infrastructure.persistence.jpa.MaterialNodeJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface MaterialNodeJpaRepository extends JpaRepository<MaterialNodeJpaEntity, Long> {
    List<MaterialNodeJpaEntity> findByParentNodeId(Long parentNodeId);


    List<MaterialNodeJpaEntity> findByKind(MaterialNodeKind kind);

    @Query(value = """
        SELECT mn.* FROM material_node mn
        JOIN material m ON mn.id = m.material_node_id
        WHERE m.exam_family_id = :examFamilyId
          AND mn.kind = :kind
          AND (:skillId IS NULL OR mn.skill_id = :skillId)
    """, nativeQuery = true)
    List<MaterialNodeJpaEntity> findByKindAndExamFamilyIdAndSkillId(@Param("kind") MaterialNodeKind kind, @Param("examFamilyId") Long examFamilyId, @Param("skillId") Long skillId);

    Optional<MaterialNodeJpaEntity> findByParentNodeIdAndDisplayOrder(Long parentNodeId, Integer displayOrder);

    List<MaterialNodeJpaEntity> findByMaterialId(Long materialId);

    @Query("""
        SELECT n.materialId
        FROM MaterialNodeJpaEntity n
        WHERE n.id = :nodeId
        """)
    Optional<Long> findMaterialIdByNodeId(
            @Param("nodeId") Long nodeId);
}

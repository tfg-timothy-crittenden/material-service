package com.timcritt.tfg.infrastructure.persistence.spring;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import com.timcritt.tfg.infrastructure.persistence.jpa.MaterialAssetEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MaterialAssetJpaRepository extends JpaRepository<MaterialAssetEntity, Long> {

    List<MaterialAssetEntity> findByMaterialNode_Id(Long materialNodeId);

    List<MaterialAssetEntity> findByMaterialNode_IdIn(
            Collection<Long> materialNodeIds
    );

    @Query("""
        SELECT DISTINCT a.materialNode.materialId
        FROM MaterialAssetEntity a
        WHERE a.storageKey = :storageKey
        """)
    List<Long> findMaterialIdsByStorageKey(
            @Param("storageKey") String storageKey);
}

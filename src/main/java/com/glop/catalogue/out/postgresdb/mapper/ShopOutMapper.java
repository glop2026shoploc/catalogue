package com.glop.catalogue.out.postgresdb.mapper;

import com.glop.catalogue.domain.model.shop.CategoryModel;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.model.shop.ShopAddressModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.out.postgresdb.entity.AddressEntity;
import com.glop.catalogue.out.postgresdb.entity.CategoryEntity;
import com.glop.catalogue.out.postgresdb.entity.OpeningHoursEntity;
import com.glop.catalogue.out.postgresdb.entity.ProductEntity;
import com.glop.catalogue.out.postgresdb.entity.ShopEntity;
import org.mapstruct.Mapper;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;
@Mapper(
        componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.ERROR,
        uses = AddressOutMapper.class,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR
)
public interface ShopOutMapper {

    @Mapping(target = "favorite", ignore = true)
    @Mapping(target = "siret", source = "siretNumber")
    ShopModel toShopModel(ShopEntity shopEntity);

    List<ShopModel> toShopModels(List<ShopEntity> shopEntities);

    ShopAddressModel toShopAddressModel(AddressEntity addressEntity);

    /** Les catégories sont rattachées par l'adapter. */
    @Mapping(target = "shopId", ignore = true)
    @Mapping(target = "siretNumber", source = "siret")
    @Mapping(target = "category", ignore = true)
    ShopEntity toShopEntity(ShopModel shopModel);

    @Mapping(target = "addressId", ignore = true)
    AddressEntity toAddressEntity(ShopAddressModel addressModel);

    CategoryModel toCategoryModel(CategoryEntity categoryEntity);

    List<CategoryModel> toCategoryModels(List<CategoryEntity> categoryEntities);

    List<OpeningHoursModel> toOpeningHoursModels(List<OpeningHoursEntity> openingHoursEntities);

    List<ProductModel> toProductModels(List<ProductEntity> productEntities);

    default List<UUID> toCategoryIds(Set<CategoryEntity> categories) {
        return categories == null ? List.of() : categories.stream().map(CategoryEntity::getCategoryId).toList();
    }

    @Mapping(target = "openingHoursId", ignore = true)
    @Mapping(target = "shop", ignore = true)
    OpeningHoursEntity toOpeningHoursEntity(OpeningHoursModel openingHoursModel);

    OpeningHoursModel toOpeningHoursModel(OpeningHoursEntity openingHoursEntity);

}

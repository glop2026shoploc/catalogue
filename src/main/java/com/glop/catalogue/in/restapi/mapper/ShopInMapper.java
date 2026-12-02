package com.glop.catalogue.in.restapi.mapper;

import com.glop.catalogue.domain.model.shop.CategoryModel;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.in.restapi.payload.shop.CategoryPayload;
import com.glop.catalogue.in.restapi.payload.shop.OpeningHoursPayload;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import com.glop.catalogue.in.restapi.payload.shop.ShopCreationPayload;
import com.glop.catalogue.in.restapi.payload.shop.ShopPayload;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.UUID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ShopInMapper {

    @Mapping(target = "favorite", ignore = true)
    @Mapping(target = "shopId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "address.addressId", ignore = true)
    @Mapping(target = "category.categoryId", source = "categoryId")
    @Mapping(target = "category.name", ignore = true)
    ShopModel toShopModel(ShopCreationPayload payload);

    ShopPayload toShopPayload(ShopModel shopModel);

    List<ShopPayload> toShopPayloads(List<ShopModel> shopModels);

    List<CategoryPayload> toCategoryPayloads(List<CategoryModel> categoryModels);

    List<OpeningHoursModel> toOpeningHoursModels(List<OpeningHoursPayload> payloads);

    List<OpeningHoursPayload> toOpeningHoursPayloads(List<OpeningHoursModel> openingHoursModels);

    List<ProductPayload> toProductPayloads(List<ProductModel> productModels);
}

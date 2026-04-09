package com.foodrescue.app.discovery.repository;

import com.foodrescue.app.discovery.dto.DiscoveryBagResponse;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcDiscoveryRepository implements DiscoveryRepository {

    private static final String NEARBY_QUERY = """
        SELECT
          b.id,
          s.id AS store_id,
          s.display_name AS store_display_name,
          b.title,
          s.category,
          b.sale_price,
          b.estimated_retail_value,
          b.sale_end_at,
          b.pickup_start_at,
          b.pickup_end_at,
          CASE WHEN :has_location THEN
            ST_Distance(s.location, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography)
          ELSE NULL END AS distance_meters,
          ST_Y(s.location::geometry) AS store_lat,
          ST_X(s.location::geometry) AS store_lng
        FROM surprise_bag_batches b
        JOIN stores s ON s.id = b.store_id
        WHERE b.status = 'PUBLISHED'
          AND s.merchant_status = 'ACTIVE'
          AND b.sale_end_at > NOW()
          AND (:category IS NULL OR UPPER(s.category) = :category)
          AND (:city IS NULL OR UPPER(s.city) = :city)
          AND (:max_sale_price IS NULL OR b.sale_price <= :max_sale_price)
          AND (b.stock_total - b.reserved_qty - b.redeemed_qty - b.cancelled_qty) > 0
          AND (
            NOT :use_radius
            OR ST_DWithin(
              s.location,
              ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
              :radius_meters
            )
          )
        ORDER BY distance_meters ASC NULLS LAST, b.sale_price ASC
        LIMIT :limit OFFSET :offset
        """;

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcDiscoveryRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<DiscoveryBagResponse> findNearbyBags(
      double latitude,
      double longitude,
      int radiusMeters,
      int limit,
      int offset,
      String category,
      String city,
      BigDecimal maxSalePrice
    ) {
        boolean hasLocation = latitude != 0 || longitude != 0;
        boolean useRadius = hasLocation && radiusMeters > 0;

        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("lat", hasLocation ? latitude : 0.0)
            .addValue("lng", hasLocation ? longitude : 0.0)
            .addValue("has_location", hasLocation)
            .addValue("use_radius", useRadius)
            .addValue("radius_meters", useRadius ? (double) radiusMeters : 0.0)
            .addValue("limit", limit)
            .addValue("offset", offset)
            .addValue("category", category, java.sql.Types.VARCHAR)
            .addValue("city", city, java.sql.Types.VARCHAR)
            .addValue("max_sale_price", maxSalePrice, java.sql.Types.NUMERIC);

        return jdbcTemplate.query(NEARBY_QUERY, params, (rs, rowNum) -> new DiscoveryBagResponse(
            rs.getLong("id"),
            rs.getLong("store_id"),
            rs.getString("store_display_name"),
            rs.getString("title"),
            rs.getString("category"),
            rs.getBigDecimal("sale_price"),
            rs.getBigDecimal("estimated_retail_value"),
            rs.getObject("sale_end_at", java.time.OffsetDateTime.class),
            rs.getObject("pickup_start_at", java.time.OffsetDateTime.class),
            rs.getObject("pickup_end_at", java.time.OffsetDateTime.class),
            rs.getDouble("distance_meters"),
            rs.getObject("store_lat") != null ? rs.getDouble("store_lat") : null,
            rs.getObject("store_lng") != null ? rs.getDouble("store_lng") : null
        ));
    }
}

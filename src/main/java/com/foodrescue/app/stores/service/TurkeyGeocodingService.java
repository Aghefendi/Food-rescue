package com.foodrescue.app.stores.service;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Resolves approximate geographic coordinates for Turkish cities and districts
 * using a pre-seeded lookup table (turkey_city_coordinates).
 *
 * Strategy:
 *  1. Try exact (city, district) match
 *  2. Fall back to city-level center (district IS NULL row)
 *  3. Return null if city is unknown (store can still be created without location)
 */
@Service
public class TurkeyGeocodingService {

    private static final Logger log = LoggerFactory.getLogger(TurkeyGeocodingService.class);
    private static final int SRID = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), SRID);

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public TurkeyGeocodingService(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Resolve a PostGIS Point for the given city and district.
     * Returns null if the city is not found in the lookup table.
     */
    public Point resolveLocation(String city, String district) {
        if (city == null || city.isBlank()) {
            return null;
        }

        String normalizedCity = normalizeText(city);
        String normalizedDistrict = district != null && !district.isBlank() ? normalizeText(district) : null;

        // Step 1: Try exact city+district match
        if (normalizedDistrict != null) {
            Double[] coords = lookup(normalizedCity, normalizedDistrict);
            if (coords != null) {
                return toPoint(coords[0], coords[1]);
            }
        }

        // Step 2: Fall back to city center (district IS NULL)
        Double[] coords = lookup(normalizedCity, null);
        if (coords != null) {
            return toPoint(coords[0], coords[1]);
        }

        log.warn("No geocoding match for city='{}', district='{}'. Store location will remain null.", city, district);
        return null;
    }

    private Double[] lookup(String city, String district) {
        String sql;
        MapSqlParameterSource params = new MapSqlParameterSource();
        params.addValue("city", city);

        if (district != null) {
            sql = "SELECT latitude, longitude FROM turkey_city_coordinates WHERE LOWER(city) = LOWER(:city) AND LOWER(district) = LOWER(:district) LIMIT 1";
            params.addValue("district", district);
        } else {
            sql = "SELECT latitude, longitude FROM turkey_city_coordinates WHERE LOWER(city) = LOWER(:city) AND district IS NULL LIMIT 1";
        }

        var results = jdbcTemplate.query(sql, params, (rs, rowNum) ->
            new Double[]{rs.getDouble("latitude"), rs.getDouble("longitude")}
        );

        return results.isEmpty() ? null : results.get(0);
    }

    private Point toPoint(double latitude, double longitude) {
        // PostGIS geography expects (longitude, latitude) order
        return GEOMETRY_FACTORY.createPoint(new Coordinate(longitude, latitude));
    }

    private String normalizeText(String text) {
        return text.strip();
    }
}

package com.suiyi.api.locations;

import static org.hamcrest.Matchers.blankOrNullString;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.suiyi.api.SuiyiApiApplication;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = SuiyiApiApplication.class)
@AutoConfigureMockMvc
class LocationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldCreateLocationWithIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(locationRequest("西湖边", 30.246026, 120.150717)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.locationId", not(blankOrNullString())))
                .andExpect(jsonPath("$.data.name", is("西湖边")))
                .andExpect(jsonPath("$.data.createdAt", not(blankOrNullString())));
    }

    @Test
    void shouldRejectInvalidCoordinates() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(locationRequest("不存在的纬度", 91.0, 120.150717)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidLongitude() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-invalid-longitude")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(locationRequest("不存在的经度", 30.246026, 181.0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectMissingLongitude() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-missing-longitude")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "缺少经度",
                                  "latitude": 30.246026,
                                  "address": "浙江省杭州市西湖区",
                                  "placeType": "scenic",
                                  "source": "manual",
                                  "startedAt": "2026-06-04T18:00:00+08:00",
                                  "endedAt": "2026-06-04T19:00:00+08:00"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectEndedAtBeforeStartedAt() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-invalid-time")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "时间倒置地点",
                                  "latitude": 30.246026,
                                  "longitude": 120.150717,
                                  "address": "浙江省杭州市西湖区",
                                  "placeType": "scenic",
                                  "source": "manual",
                                  "startedAt": "2026-06-04T19:00:00+08:00",
                                  "endedAt": "2026-06-04T18:00:00+08:00"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidLocationSource() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-invalid-source")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "来源非法地点",
                                  "latitude": 30.246026,
                                  "longitude": 120.150717,
                                  "source": "external"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldDefaultMissingLocationSourceToManual() throws Exception {
        mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .header("Idempotency-Key", "location-create-source-default")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "默认手动地点",
                                  "latitude": 30.246026,
                                  "longitude": 120.150717
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source", is("manual")));
    }

    @Test
    void shouldReturnSameLocationForSameIdempotencyKey() throws Exception {
        String firstLocationId = createLocation("location-create-idempotent", "第一次地点");
        String secondLocationId = createLocation("location-create-idempotent", "第二次地点");

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].locationId", is(firstLocationId)))
                .andExpect(jsonPath("$.data.items[0].locationId", is(secondLocationId)))
                .andExpect(jsonPath("$.data.items[0].name", is("第一次地点")));
    }

    @Test
    void shouldScopeIdempotencyKeyByUser() throws Exception {
        String firstLocationId = createLocation("location-create-same-key", "自己的地点");
        String otherLocationId = createLocation(
                "location-create-same-key",
                "别人同键地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].locationId", is(firstLocationId)))
                .andExpect(content().string(not(containsString(otherLocationId))));
    }

    @Test
    void shouldListOnlyCurrentUsersLocations() throws Exception {
        String otherLocationId = createLocation(
                "location-other-user-list",
                "别人家的地点",
                "Bearer access_user_other-user"
        );
        String currentLocationId = createLocation("location-current-user-list", "自己的地点");

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.items[0].locationId", is(currentLocationId)))
                .andExpect(content().string(not(containsString(otherLocationId))));
    }

    @Test
    void shouldListLocationsWithCursorPagination() throws Exception {
        String firstLocationId = createLocationAt(
                "location-list-cursor-1",
                "游标第一页地点",
                "2026-06-10T10:00:00+08:00",
                "2026-06-10T11:00:00+08:00"
        );
        String secondLocationId = createLocationAt(
                "location-list-cursor-2",
                "游标第二页地点",
                "2026-06-10T12:00:00+08:00",
                "2026-06-10T13:00:00+08:00"
        );

        MvcResult firstPage = mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-10T00:00:00+08:00")
                        .param("endAt", "2026-06-10T23:59:59+08:00")
                        .param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].locationId", is(secondLocationId)))
                .andExpect(jsonPath("$.data.pageInfo.hasMore", is(true)))
                .andExpect(jsonPath("$.data.pageInfo.nextCursor", not(blankOrNullString())))
                .andReturn();

        String nextCursor = JsonPath.read(firstPage.getResponse().getContentAsString(), "$.data.pageInfo.nextCursor");

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "2026-06-10T00:00:00+08:00")
                        .param("endAt", "2026-06-10T23:59:59+08:00")
                        .param("limit", "1")
                        .param("cursor", nextCursor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].locationId", is(firstLocationId)))
                .andExpect(jsonPath("$.data.pageInfo.hasMore", is(false)));
    }

    @Test
    void shouldRejectInvalidLocationListCursor() throws Exception {
        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("cursor", "not-a-valid-cursor"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectMalformedLocationListCursorPayload() throws Exception {
        String malformedCursor = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("not-a-date|location-id".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("cursor", malformedCursor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectLocationListCursorWithMalformedLocationId() throws Exception {
        String malformedCursor = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("2026-06-04T10:00:00+08:00|not-a-uuid".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("cursor", malformedCursor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidLocationListStartAt() throws Exception {
        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("startAt", "bad-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldRejectInvalidLocationListLimit() throws Exception {
        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));
    }

    @Test
    void shouldUpdateLocation() throws Exception {
        String locationId = createLocation("location-update-1", "更新前地点");

        mockMvc.perform(patch("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "更新后地点",
                                  "address": "浙江省杭州市西湖区",
                                  "placeType": "scenic",
                                  "startedAt": "2026-06-04T18:00:00+08:00",
                                  "endedAt": "2026-06-04T19:00:00+08:00"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.locationId", is(locationId)))
                .andExpect(jsonPath("$.data.updatedAt", not(blankOrNullString())));

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].name", is("更新后地点")))
                .andExpect(jsonPath("$.data.items[0].address", is("浙江省杭州市西湖区")))
                .andExpect(jsonPath("$.data.items[0].placeType", is("scenic")));
    }

    @Test
    void shouldNotUpdateOtherUsersLocation() throws Exception {
        String locationId = createLocation(
                "location-other-user-update",
                "别人不应被更新的地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(patch("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "越权更新地点"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")))
                .andExpect(content().string(not(containsString("别人不应被更新的地点"))));
    }

    @Test
    void shouldNotPersistPartialChangesWhenUpdateFails() throws Exception {
        String locationId = createLocation("location-update-invalid-time", "原始地点");

        mockMvc.perform(patch("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "不应被保存的地点",
                                  "startedAt": "2026-06-04T20:00:00+08:00"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.invalid_request")));

        MvcResult listResult = mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("不应被保存的地点"))))
                .andReturn();

        Map<String, Object> location = findLocationById(listResult, locationId);
        org.assertj.core.api.Assertions.assertThat(location)
                .containsEntry("name", "原始地点")
                .containsEntry("startedAt", "2026-06-04T10:00:00Z")
                .containsEntry("endedAt", "2026-06-04T11:00:00Z");
    }

    @Test
    void shouldSoftDeleteLocation() throws Exception {
        String locationId = createLocation("location-delete-1", "删除后不应该看到的地点");

        mockMvc.perform(delete("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.locationId", is(locationId)))
                .andExpect(jsonPath("$.data.deletedAt", not(blankOrNullString())));

        mockMvc.perform(get("/api/v1/app/locations")
                        .header("Authorization", "Bearer access_test-token"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(locationId))));
    }

    @Test
    void shouldNotDeleteOtherUsersLocation() throws Exception {
        String locationId = createLocation(
                "location-other-user-delete",
                "别人不应被删除的地点",
                "Bearer access_user_other-user"
        );

        mockMvc.perform(delete("/api/v1/app/locations/{locationId}", locationId)
                        .header("Authorization", "Bearer access_test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "confirm": true
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("common.not_found")))
                .andExpect(content().string(not(containsString("别人不应被删除的地点"))));
    }

    private String createLocation(String idempotencyKey, String name) throws Exception {
        return createLocation(idempotencyKey, name, "Bearer access_test-token");
    }

    private String createLocationAt(
            String idempotencyKey,
            String name,
            String startedAt,
            String endedAt
    ) throws Exception {
        return createLocation(idempotencyKey, name, startedAt, endedAt, "Bearer access_test-token");
    }

    private String createLocation(String idempotencyKey, String name, String authorization) throws Exception {
        return createLocation(
                idempotencyKey,
                name,
                "2026-06-04T18:00:00+08:00",
                "2026-06-04T19:00:00+08:00",
                authorization
        );
    }

    private String createLocation(
            String idempotencyKey,
            String name,
            String startedAt,
            String endedAt,
            String authorization
    ) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/app/locations")
                        .header("Authorization", authorization)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(locationRequest(name, 30.246026, 120.150717, startedAt, endedAt)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.locationId");
    }

    private Map<String, Object> findLocationById(MvcResult result, String locationId) throws Exception {
        List<Map<String, Object>> locations = JsonPath.read(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.data.items"
        );
        return locations.stream()
                .filter(location -> locationId.equals(location.get("locationId")))
                .findFirst()
                .orElseThrow();
    }

    private String locationRequest(String name, double latitude, double longitude) {
        return locationRequest(
                name,
                latitude,
                longitude,
                "2026-06-04T18:00:00+08:00",
                "2026-06-04T19:00:00+08:00"
        );
    }

    private String locationRequest(
            String name,
            double latitude,
            double longitude,
            String startedAt,
            String endedAt
    ) {
        return """
                {
                  "name": "%s",
                  "latitude": %s,
                  "longitude": %s,
                  "address": "浙江省杭州市西湖区",
                  "placeType": "scenic",
                  "source": "manual",
                  "startedAt": "%s",
                  "endedAt": "%s"
                }
                """.formatted(name, latitude, longitude, startedAt, endedAt);
    }
}

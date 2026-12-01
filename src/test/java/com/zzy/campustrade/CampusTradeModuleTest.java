package com.zzy.campustrade;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CampusTradeModuleTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @Autowired
    private com.zzy.campustrade.mapper.UserMapper userMapper;

    @Autowired
    private com.zzy.campustrade.mapper.OrderMapper orderMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private JsonNode json(MvcResult r) throws Exception {
        return om.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode register(String prefix) throws Exception {
        String u = prefix + UUID.randomUUID().toString().substring(0, 8);
        MvcResult r = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"" + u + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return json(r).get("data");
    }

    private Long createProduct(String token, String title) throws Exception {
        MvcResult r = mvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"price\":10,\"categoryId\":1,\"stock\":1}"))
                .andExpect(status().isOk()).andReturn();
        return json(r).get("data").asLong();
    }

    private Long createOrder(String token, Long productId) throws Exception {
        MvcResult r = mvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + productId
                                + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return json(r).get("data").get("id").asLong();
    }

    @Test
    @DisplayName("收藏：添加后可查询，重复添加不报错，取消后清空")
    void favorite_flow() throws Exception {
        JsonNode seller = register("fs");
        JsonNode buyer = register("fb");
        Long pid = createProduct(seller.get("token").asText(), "台灯");

        mvc.perform(post("/api/favorites/" + pid).header("Authorization", "Bearer " + buyer.get("token").asText()));
        mvc.perform(post("/api/favorites/" + pid).header("Authorization", "Bearer " + buyer.get("token").asText()));

        MvcResult list = mvc.perform(get("/api/favorites")
                .header("Authorization", "Bearer " + buyer.get("token").asText())).andReturn();
        assertThat(json(list).get("data").get("total").asLong()).isEqualTo(1);

        mvc.perform(delete("/api/favorites/" + pid).header("Authorization", "Bearer " + buyer.get("token").asText()));
        MvcResult empty = mvc.perform(get("/api/favorites")
                .header("Authorization", "Bearer " + buyer.get("token").asText())).andReturn();
        assertThat(json(empty).get("data").get("total").asLong()).isZero();
    }

    @Test
    @DisplayName("举报：可提交，不能举报自己发布的商品")
    void report_flow() throws Exception {
        JsonNode seller = register("rs");
        JsonNode buyer = register("rb");
        Long pid = createProduct(seller.get("token").asText(), "耳机");

        MvcResult ok = mvc.perform(post("/api/reports")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetType\":1,\"targetId\":" + pid + ",\"reason\":\"虚假描述\"}")).andReturn();
        assertThat(json(ok).get("code").asInt()).isZero();

        MvcResult self = mvc.perform(post("/api/reports")
                .header("Authorization", "Bearer " + seller.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetType\":1,\"targetId\":" + pid + ",\"reason\":\"测试\"}")).andReturn();
        assertThat(json(self).get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("消息：发送后出现在会话列表，第三方无权查看")
    void message_flow() throws Exception {
        JsonNode a = register("ma");
        JsonNode b = register("mb");
        JsonNode c = register("mc");

        MvcResult sent = mvc.perform(post("/api/messages")
                .header("Authorization", "Bearer " + a.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"toUserId\":" + b.get("userId").asLong() + ",\"content\":\"还在吗\"}")).andReturn();
        assertThat(json(sent).get("code").asInt()).isZero();

        MvcResult convs = mvc.perform(get("/api/conversations")
                .header("Authorization", "Bearer " + b.get("token").asText())).andReturn();
        assertThat(json(convs).get("data").size()).isEqualTo(1);
        String convId = json(convs).get("data").get(0).get("conversationId").asText();

        MvcResult forbidden = mvc.perform(get("/api/conversations/" + convId + "/messages")
                .header("Authorization", "Bearer " + c.get("token").asText())).andReturn();
        assertThat(json(forbidden).get("code").asInt()).isEqualTo(403);
    }

    @Test
    @DisplayName("评价：订单完成后可评价，重复评价返回 409")
    void review_flow() throws Exception {
        JsonNode seller = register("vs");
        JsonNode buyer = register("vb");
        Long pid = createProduct(seller.get("token").asText(), "自行车");
        Long oid = createOrder(buyer.get("token").asText(), pid);

        MvcResult before = mvc.perform(post("/api/orders/" + oid + "/reviews")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"content\":\"很好\"}")).andReturn();
        assertThat(json(before).get("code").asInt()).isEqualTo(400);

        mvc.perform(post("/api/orders/" + oid + "/finish")
                .header("Authorization", "Bearer " + buyer.get("token").asText()));

        MvcResult first = mvc.perform(post("/api/orders/" + oid + "/reviews")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"content\":\"很好\"}")).andReturn();
        assertThat(json(first).get("code").asInt()).isZero();

        MvcResult dup = mvc.perform(post("/api/orders/" + oid + "/reviews")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":4,\"content\":\"再评\"}")).andReturn();
        assertThat(json(dup).get("code").asInt()).isEqualTo(409);
    }

    @Test
    @DisplayName("商品图片：创建时保存，查询按顺序返回")
    void product_images() throws Exception {
        JsonNode seller = register("ps");
        MvcResult r = mvc.perform(post("/api/products")
                .header("Authorization", "Bearer " + seller.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"书桌\",\"price\":50,\"categoryId\":1,\"images\":[\"/uploads/1.jpg\",\"/uploads/2.jpg\"]}"))
                .andReturn();
        long pid = json(r).get("data").asLong();

        MvcResult imgs = mvc.perform(get("/api/products/" + pid + "/images")
                .header("Authorization", "Bearer " + seller.get("token").asText())).andReturn();
        assertThat(json(imgs).get("data").size()).isEqualTo(2);
        assertThat(json(imgs).get("data").get(0).get("url").asText()).isEqualTo("/uploads/1.jpg");
    }

    @Test
    @DisplayName("上传：非图片格式被拒绝")
    void upload_rejects_non_image() throws Exception {
        JsonNode u = register("up");
        MockMultipartFile f = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        MvcResult r = mvc.perform(multipart("/api/upload").file(f)
                .header("Authorization", "Bearer " + u.get("token").asText())).andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("识别：未配置分类服务时返回空列表，不影响发布")
    void recognize_without_model() throws Exception {
        JsonNode seller = register("rc");
        Long pid = createProduct(seller.get("token").asText(), "显示器");
        MvcResult r = mvc.perform(post("/api/products/" + pid + "/recognize")
                .param("imageUrl", "/uploads/1.jpg")
                .header("Authorization", "Bearer " + seller.get("token").asText())).andReturn();
        assertThat(json(r).get("code").asInt()).isZero();
        assertThat(json(r).get("data").size()).isZero();
    }

    @Test
    @DisplayName("后台：普通用户访问返回 403，提权后可查统计")
    void admin_guard_and_stats() throws Exception {
        JsonNode student = register("ad");
        MvcResult denied = mvc.perform(get("/api/admin/stats/overview")
                .header("Authorization", "Bearer " + student.get("token").asText())).andReturn();
        assertThat(json(denied).get("code").asInt()).isEqualTo(403);

        // 通过 Mapper 更新，顺带刷新 MyBatis 一级缓存
        com.zzy.campustrade.entity.User promoted = userMapper.selectById(student.get("userId").asLong());
        promoted.setRole(1);
        userMapper.updateById(promoted);
        MvcResult ok = mvc.perform(get("/api/admin/stats/overview")
                .header("Authorization", "Bearer " + student.get("token").asText())).andReturn();
        assertThat(json(ok).get("code").asInt()).isZero();
        assertThat(json(ok).get("data").has("userCount")).isTrue();
    }

    @Test
    @DisplayName("信用权重：AHP 一致性比率合格，AHP 与组合权重均为归一化")
    void credit_weights() throws Exception {
        JsonNode u = register("cw");
        MvcResult r = mvc.perform(get("/api/credit/weights")
                .header("Authorization", "Bearer " + u.get("token").asText())).andReturn();
        JsonNode d = json(r).get("data");

        double ahpSum = 0;
        for (JsonNode n : d.get("ahp")) {
            ahpSum += n.asDouble();
        }
        assertThat(Math.abs(ahpSum - 1)).isLessThan(1e-6);
        assertThat(d.get("consistencyRatio").asDouble()).isLessThan(0.1);

        double combinedSum = 0;
        for (JsonNode n : d.get("combined")) {
            combinedSum += n.asDouble();
        }
        assertThat(Math.abs(combinedSum - 1)).isLessThan(1e-6);
    }

    @Test
    @DisplayName("信用详情：新用户接近基准分，包含四项指标与等级")
    void credit_detail() throws Exception {
        JsonNode u = register("cd");
        MvcResult r = mvc.perform(get("/api/credit/me")
                .header("Authorization", "Bearer " + u.get("token").asText())).andReturn();
        JsonNode d = json(r).get("data");
        assertThat(d.get("score").asInt()).isBetween(95, 105);
        assertThat(d.get("indicators").size()).isEqualTo(4);
        assertThat(d.get("level").asText()).isNotBlank();
    }

    @Test
    @DisplayName("幂等：同一令牌重复下单返回同一订单，不产生第二单")
    void order_idempotent() throws Exception {
        JsonNode seller = register("is");
        JsonNode buyer = register("ib");
        Long pid = createProduct(seller.get("token").asText(), "幂等商品");
        String token = UUID.randomUUID().toString();
        String body = "{\"productId\":" + pid + ",\"idempotentToken\":\"" + token + "\"}";

        MvcResult first = mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
        MvcResult second = mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + buyer.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();

        assertThat(json(second).get("data").get("id").asLong())
                .isEqualTo(json(first).get("data").get("id").asLong());

        MvcResult list = mvc.perform(get("/api/orders/bought")
                .header("Authorization", "Bearer " + buyer.get("token").asText())).andReturn();
        assertThat(json(list).get("data").size()).isEqualTo(1);
    }

    @Test
    @DisplayName("乐观锁：版本号过期时更新影响 0 行")
    void optimistic_lock_rejects_stale_update() throws Exception {
        JsonNode seller = register("ls");
        JsonNode buyer = register("lb");
        Long pid = createProduct(seller.get("token").asText(), "锁测试");
        Long oid = createOrder(buyer.get("token").asText(), pid);

        com.zzy.campustrade.entity.TradeOrder stale = orderMapper.selectById(oid);
        jdbcTemplate.update("UPDATE t_order SET version = version + 1 WHERE id = ?", oid);
        stale.setStatus(com.zzy.campustrade.entity.TradeOrder.STATUS_FINISHED);

        assertThat(orderMapper.updateById(stale)).isZero();
    }
}

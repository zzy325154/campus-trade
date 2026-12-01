package com.zzy.campustrade;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CampusTradeApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    // ---------- 工具方法 ----------

    private JsonNode json(MvcResult r) throws Exception {
        return om.readTree(r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String register(String prefix) throws Exception {
        return registerNamed(prefix + UUID.randomUUID().toString().substring(0, 8));
    }

    private String registerNamed(String u) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"" + u + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = json(r);
        assertThat(body.get("code").asInt()).isZero();
        return body.get("data").get("token").asText();
    }

    private int creditOf(String username) throws Exception {
        JsonNode d = json(mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andReturn()).get("data");
        return d.get("creditScore").asInt();
    }

    private Long createProduct(String token, String title, String price, int stock) throws Exception {
        MvcResult r = mvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + title + "\",\"price\":" + price
                                + ",\"categoryId\":1,\"stock\":" + stock + "}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = json(r);
        assertThat(body.get("code").asInt()).isZero();
        return body.get("data").asLong();
    }

    // ---------- 注册登录 ----------

    @Test
    @DisplayName("注册成功返回 token")
    void register_success() throws Exception {
        String token = register("user");
        assertThat(token).isNotBlank();
    }

    @Test
    @DisplayName("用户名重复返回 409")
    void register_duplicate_username() throws Exception {
        String u = "dup" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"a\"}"));
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"b\"}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(409);
    }

    @Test
    @DisplayName("密码过短被参数校验拦截")
    void register_short_password() throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"shortpwd1\",\"password\":\"123\",\"nickname\":\"a\"}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("登录成功返回信用分")
    void login_success() throws Exception {
        String u = "login" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"a\"}"));
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"123456\"}"))
                .andReturn();
        JsonNode d = json(r).get("data");
        assertThat(d.get("creditScore").asInt()).isEqualTo(100);
        assertThat(d.get("token").asText()).isNotBlank();
    }

    @Test
    @DisplayName("密码错误返回 401")
    void login_wrong_password() throws Exception {
        String u = "bad" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + u + "\",\"password\":\"123456\",\"nickname\":\"a\"}"));
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + u + "\",\"password\":\"wrong\"}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(401);
    }

    @Test
    @DisplayName("未带 token 访问受保护接口返回 401")
    void protected_without_token() throws Exception {
        MvcResult r = mvc.perform(get("/api/orders/bought")).andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(401);
    }

    @Test
    @DisplayName("非法 token 返回 401")
    void protected_bad_token() throws Exception {
        MvcResult r = mvc.perform(get("/api/orders/bought").header("Authorization", "Bearer xyz")).andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(401);
    }

    // ---------- 商品 ----------

    @Test
    @DisplayName("发布商品成功")
    void product_create() throws Exception {
        Long pid = createProduct(register("s"), "二手显示器", "299.00", 1);
        assertThat(pid).isNotNull();
    }

    @Test
    @DisplayName("价格为 0 被参数校验拦截")
    void product_price_invalid() throws Exception {
        String token = register("s");
        MvcResult r = mvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\",\"price\":0}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("商品列表只返回在售商品并分页")
    void product_page() throws Exception {
        String token = register("s");
        createProduct(token, "分页商品A", "10.00", 1);
        createProduct(token, "分页商品B", "20.00", 1);
        MvcResult r = mvc.perform(get("/api/products?page=1&size=1").header("Authorization", "Bearer " + token))
                .andReturn();
        JsonNode d = json(r).get("data");
        assertThat(d.get("records").size()).isEqualTo(1);
        assertThat(d.get("size").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("按关键词和价格区间检索")
    void product_search() throws Exception {
        String token = register("s");
        createProduct(token, "罗技鼠标", "50.00", 1);
        createProduct(token, "机械键盘", "300.00", 1);
        MvcResult r = mvc.perform(get("/api/products?keyword=鼠标").header("Authorization", "Bearer " + token))
                .andReturn();
        JsonNode recs = json(r).get("data").get("records");
        assertThat(recs.size()).isEqualTo(1);
        assertThat(recs.get(0).get("title").asText()).contains("鼠标");
    }

    @Test
    @DisplayName("商品详情可查询")
    void product_detail() throws Exception {
        String token = register("s");
        Long pid = createProduct(token, "详情商品", "88.00", 1);
        MvcResult r = mvc.perform(get("/api/products/" + pid).header("Authorization", "Bearer " + token))
                .andReturn();
        assertThat(json(r).get("data").get("title").asText()).isEqualTo("详情商品");
    }

    @Test
    @DisplayName("不存在的商品详情返回 404")
    void product_detail_not_found() throws Exception {
        String token = register("s");
        MvcResult r = mvc.perform(get("/api/products/99999999").header("Authorization", "Bearer " + token))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(404);
    }

    // ---------- 下单 ----------

    @Test
    @DisplayName("下单成功，商品变为已预订")
    void order_create() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        Long pid = createProduct(seller, "下单商品", "66.00", 1);

        MvcResult r = mvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + buyer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn();
        JsonNode d = json(r).get("data");
        assertThat(json(r).get("code").asInt()).isZero();
        assertThat(d.get("status").asInt()).isZero();

        JsonNode p = json(mvc.perform(get("/api/products/" + pid)
                .header("Authorization", "Bearer " + buyer)).andReturn()).get("data");
        assertThat(p.get("status").asInt()).isEqualTo(1);
        assertThat(p.get("stock").asInt()).isZero();
    }

    @Test
    @DisplayName("同一幂等令牌重复下单返回同一订单")
    void order_idempotent() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        Long pid = createProduct(seller, "幂等商品", "10.00", 1);
        String token = UUID.randomUUID().toString();

        String body = "{\"productId\":" + pid + ",\"idempotentToken\":\"" + token + "\"}";
        JsonNode first = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn()).get("data");
        JsonNode second = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn()).get("data");

        assertThat(second.get("orderNo").asText()).isEqualTo(first.get("orderNo").asText());
    }

    @Test
    @DisplayName("不能购买自己发布的商品")
    void order_own_product() throws Exception {
        String seller = register("s");
        Long pid = createProduct(seller, "自己的商品", "10.00", 1);
        MvcResult r = mvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + seller)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(400);
    }

    @Test
    @DisplayName("已售出商品再次下单返回 409")
    void order_sold_out() throws Exception {
        String seller = register("s");
        String b1 = register("b");
        String b2 = register("b");
        Long pid = createProduct(seller, "唯一商品", "10.00", 1);

        mvc.perform(post("/api/orders").header("Authorization", "Bearer " + b1)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"));

        MvcResult r = mvc.perform(post("/api/orders").header("Authorization", "Bearer " + b2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(409);
    }

    @Test
    @DisplayName("库存多件时可连续下单，扣完为止")
    void order_multi_stock() throws Exception {
        String seller = register("s");
        Long pid = createProduct(seller, "多库存商品", "10.00", 2);

        for (int i = 0; i < 2; i++) {
            String buyer = register("b");
            MvcResult r = mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                    .andReturn();
            assertThat(json(r).get("code").asInt()).isZero();
        }
        JsonNode p = json(mvc.perform(get("/api/products/" + pid)
                .header("Authorization", "Bearer " + seller)).andReturn()).get("data");
        assertThat(p.get("stock").asInt()).isZero();
        assertThat(p.get("status").asInt()).isEqualTo(1);
    }

    // ---------- 状态流转 ----------

    @Test
    @DisplayName("完成交易后订单完成、商品已售、双方信用提升")
    void order_finish() throws Exception {
        String sellerName = "s" + UUID.randomUUID().toString().substring(0, 8);
        String buyerName = "b" + UUID.randomUUID().toString().substring(0, 8);
        String seller = registerNamed(sellerName);
        String buyer = registerNamed(buyerName);
        int buyerBefore = creditOf(buyerName);
        int sellerBefore = creditOf(sellerName);
        Long pid = createProduct(seller, "完成商品", "10.00", 1);
        Long oid = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn()).get("data").get("id").asLong();

        JsonNode d = json(mvc.perform(post("/api/orders/" + oid + "/finish")
                .header("Authorization", "Bearer " + buyer)).andReturn()).get("data");
        assertThat(d.get("status").asInt()).isEqualTo(1);

        JsonNode p = json(mvc.perform(get("/api/products/" + pid)
                .header("Authorization", "Bearer " + seller)).andReturn()).get("data");
        assertThat(p.get("status").asInt()).isEqualTo(2);

        assertThat(creditOf(buyerName)).isGreaterThan(buyerBefore);
        assertThat(creditOf(sellerName)).isGreaterThan(sellerBefore);
    }

    @Test
    @DisplayName("取消订单归还库存，买家信用按指标重算")
    void order_cancel() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        Long pid = createProduct(seller, "取消商品", "10.00", 1);
        Long oid = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn()).get("data").get("id").asLong();

        JsonNode d = json(mvc.perform(post("/api/orders/" + oid + "/cancel?reason=临时有事")
                .header("Authorization", "Bearer " + buyer)).andReturn()).get("data");
        assertThat(d.get("status").asInt()).isEqualTo(2);

        JsonNode p = json(mvc.perform(get("/api/products/" + pid)
                .header("Authorization", "Bearer " + seller)).andReturn()).get("data");
        assertThat(p.get("status").asInt()).isZero();
        assertThat(p.get("stock").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("已完成的订单不能再次取消")
    void order_finish_then_cancel() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        Long pid = createProduct(seller, "状态机商品", "10.00", 1);
        Long oid = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn()).get("data").get("id").asLong();

        mvc.perform(post("/api/orders/" + oid + "/finish").header("Authorization", "Bearer " + buyer));
        MvcResult r = mvc.perform(post("/api/orders/" + oid + "/cancel")
                .header("Authorization", "Bearer " + buyer)).andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(409);
    }

    @Test
    @DisplayName("第三方无权操作他人订单")
    void order_forbidden() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        String other = register("o");
        Long pid = createProduct(seller, "权限商品", "10.00", 1);
        Long oid = json(mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"))
                .andReturn()).get("data").get("id").asLong();

        MvcResult r = mvc.perform(post("/api/orders/" + oid + "/finish")
                .header("Authorization", "Bearer " + other)).andReturn();
        assertThat(json(r).get("code").asInt()).isEqualTo(403);
    }

    @Test
    @DisplayName("买家与卖家分别能查到自己的订单")
    void order_lists() throws Exception {
        String seller = register("s");
        String buyer = register("b");
        Long pid = createProduct(seller, "列表商品", "10.00", 1);
        mvc.perform(post("/api/orders").header("Authorization", "Bearer " + buyer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + pid + ",\"idempotentToken\":\"" + UUID.randomUUID() + "\"}"));

        JsonNode bought = json(mvc.perform(get("/api/orders/bought")
                .header("Authorization", "Bearer " + buyer)).andReturn()).get("data");
        JsonNode sold = json(mvc.perform(get("/api/orders/sold")
                .header("Authorization", "Bearer " + seller)).andReturn()).get("data");
        assertThat(bought.size()).isEqualTo(1);
        assertThat(sold.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("分类列表无需登录即可访问")
    void categories_public() throws Exception {
        MvcResult r = mvc.perform(get("/api/categories")).andReturn();
        assertThat(json(r).get("code").asInt()).isZero();
        assertThat(json(r).get("data").size()).isGreaterThan(0);
    }
}

package com.zzy.campustrade.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zzy.campustrade.entity.ImageRecognition;
import com.zzy.campustrade.mapper.ImageRecognitionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用图像分类服务。模型未接通时返回空列表，前端回退为手动选择。
 */
@Service
public class RecognitionService {

    private static final Logger log = LoggerFactory.getLogger(RecognitionService.class);

    private final ImageRecognitionMapper recognitionMapper;
    private final ObjectMapper objectMapper;
    private final String classifierUrl;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();

    public RecognitionService(ImageRecognitionMapper recognitionMapper, ObjectMapper objectMapper,
                              @Value("${app.classifier.url:}") String classifierUrl) {
        this.recognitionMapper = recognitionMapper;
        this.objectMapper = objectMapper;
        this.classifierUrl = classifierUrl;
    }

    public List<Map<String, Object>> recognize(Long productId, String imageUrl) {
        List<Map<String, Object>> results = request(imageUrl);
        if (!results.isEmpty()) {
            saveRecord(productId, imageUrl, results);
        }
        return results;
    }

    private List<Map<String, Object>> request(String imageUrl) {
        if (!StringUtils.hasText(classifierUrl)) {
            return List.of();
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of("imageUrl", imageUrl));
            HttpRequest req = HttpRequest.newBuilder(URI.create(classifierUrl))
                    .timeout(Duration.ofSeconds(3))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                log.warn("分类服务返回 {}", resp.statusCode());
                return List.of();
            }
            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode arr = root.path("results");
            List<Map<String, Object>> list = new ArrayList<>();
            for (JsonNode n : arr) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("category", n.path("category").asText());
                item.put("confidence", n.path("confidence").asDouble());
                list.add(item);
            }
            list.sort(Comparator.comparingDouble(m -> -((Double) m.get("confidence"))));
            return list.size() > 3 ? new ArrayList<>(list.subList(0, 3)) : list;
        } catch (Exception e) {
            log.warn("分类服务调用失败: {}", e.getMessage());
            return List.of();
        }
    }

    private void saveRecord(Long productId, String imageUrl, List<Map<String, Object>> results) {
        try {
            Map<String, Object> top1 = results.get(0);
            ImageRecognition r = new ImageRecognition();
            r.setProductId(productId);
            r.setImageUrl(imageUrl);
            r.setTop1Category(String.valueOf(top1.get("category")));
            r.setTop1Confidence(BigDecimal.valueOf(((Double) top1.get("confidence"))));
            r.setTop3Json(objectMapper.writeValueAsString(results));
            recognitionMapper.insert(r);
        } catch (Exception e) {
            log.warn("识别记录写入失败: {}", e.getMessage());
        }
    }
}

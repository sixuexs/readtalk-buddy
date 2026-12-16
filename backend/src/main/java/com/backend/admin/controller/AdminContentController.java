package com.backend.admin.controller;

import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminContentService;
import com.backend.document.SimulationConfigDocument;
import com.backend.document.VirtualCharacterDocument;
import com.backend.model.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 后台内容配置端点：虚拟人物 CRUD（共用 virtual_character 集合）+ 情景模拟配置读写。
 * 鉴权由 AdminAuthInterceptor 统一处理；写操作从 request 取操作人/IP 传给服务层写审计。
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminContentController {

    private final AdminContentService contentService;

    // ==================== 虚拟人物 ====================

    /** GET /api/admin/virtual-characters → 全部虚拟人物（createdAt 倒序）。 */
    @GetMapping("/virtual-characters")
    public ApiResponse<List<VirtualCharacterDocument>> listCharacters() {
        return ApiResponse.ok(contentService.listCharacters());
    }

    /**
     * POST /api/admin/virtual-characters body{name,personality,interests,labels,description}
     * → 保存后的文档；name 空白/超长 400。
     */
    @PostMapping("/virtual-characters")
    public ApiResponse<VirtualCharacterDocument> createCharacter(
            @RequestBody VirtualCharacterDocument request, HttpServletRequest http) {
        return ApiResponse.ok(contentService.createCharacter(request,
                AdminAuthInterceptor.usernameOf(http), AdminAuthController.clientIp(http)));
    }

    /** PUT /api/admin/virtual-characters/{id} → 更新后的文档；不存在 404 / name 非法 400。 */
    @PutMapping("/virtual-characters/{id}")
    public ApiResponse<VirtualCharacterDocument> updateCharacter(
            @PathVariable String id, @RequestBody VirtualCharacterDocument request, HttpServletRequest http) {
        return ApiResponse.ok(contentService.updateCharacter(id, request,
                AdminAuthInterceptor.usernameOf(http), AdminAuthController.clientIp(http)));
    }

    /** DELETE /api/admin/virtual-characters/{id} → {deleted:true}；不存在 404。 */
    @DeleteMapping("/virtual-characters/{id}")
    public ApiResponse<Map<String, Object>> deleteCharacter(@PathVariable String id, HttpServletRequest http) {
        return ApiResponse.ok(contentService.deleteCharacter(id,
                AdminAuthInterceptor.usernameOf(http), AdminAuthController.clientIp(http)));
    }

    // ==================== 模拟配置 ====================

    /** GET /api/admin/simulation-config → 已保存文档；缺失时返回内存默认文档（不落库）。 */
    @GetMapping("/simulation-config")
    public ApiResponse<SimulationConfigDocument> getSimulationConfig() {
        return ApiResponse.ok(contentService.getSimulationConfig());
    }

    /** PUT /api/admin/simulation-config → 校验/规范化后覆盖保存；非法配置 400。 */
    @PutMapping("/simulation-config")
    public ApiResponse<SimulationConfigDocument> saveSimulationConfig(
            @RequestBody SimulationConfigDocument request, HttpServletRequest http) {
        return ApiResponse.ok(contentService.saveSimulationConfig(request,
                AdminAuthInterceptor.usernameOf(http), AdminAuthController.clientIp(http)));
    }
}

package com.shiguang.agent.tool;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 写入工具：新增、修改、删除商户与菜品。
 *
 * <p>是否真的落库由权限和用户本轮原话共同决定，判定在
 * {@code AgentToolService} 内统一完成；这里只定义模型可见的参数。</p>
 */
@Component
@RequiredArgsConstructor
public class MealWriteTools {

    private final ToolInvoker invoker;

    @Tool(name = "add_merchant", description = "新增商户。用户说的地点、店铺、摊位、食堂名字都是商户，整段作为 name；只有用户明确要求新增时才调用")
    public String addMerchant(
            @ToolParam(description = "商户名，用户说的店名或地点整段照抄") String name,
            @ToolParam(description = "商户类型：CANTEEN 食堂、DINE_IN 堂食、TAKEOUT 外卖、SHOP 小店；用户没说就不要传", required = false) String type,
            @ToolParam(description = "地点描述，用户明确说过再传", required = false) String location,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("name", name);
        args.put("type", type);
        args.put("location", location);
        return invoker.call(context, "add_merchant", args);
    }

    @Tool(name = "add_food", description = "新增菜品。必须带上用户给出的价格；商户不存在会自动创建；只有用户明确要求新增时才调用")
    public String addFood(
            @ToolParam(description = "所属商户名称", required = false) String merchant,
            @ToolParam(description = "商户 id，已知时优先传", required = false) Long merchantId,
            @ToolParam(description = "菜品名称") String name,
            @ToolParam(description = "单价，单位元，必须来自用户原话") BigDecimal price,
            @ToolParam(description = "适用餐次：1 早餐、2 午餐、3 晚餐、4 加餐；用户说多个就全部传入，不说按当前餐次", required = false) List<Integer> mealTypes,
            @ToolParam(description = "SINGLE 单品或 COMBO 套餐，默认单品", required = false) String kind,
            @ToolParam(description = "标签，用户提过再传", required = false) String tags,
            @ToolParam(description = "描述，用户提过再传", required = false) String description,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("merchant", merchant);
        args.put("merchantId", merchantId);
        args.put("name", name);
        args.put("price", price);
        args.put("mealTypes", mealTypes);
        args.put("kind", kind);
        args.put("tags", tags);
        args.put("description", description);
        return invoker.call(context, "add_food", args);
    }

    @Tool(name = "update_merchant", description = "修改用户自己添加的商户，只传要改的字段；只有用户明确要求修改时才调用")
    public String updateMerchant(
            @ToolParam(description = "原商户名", required = false) String merchant,
            @ToolParam(description = "原商户 id，已知时优先传", required = false) Long merchantId,
            @ToolParam(description = "新店名", required = false) String name,
            @ToolParam(description = "新商户类型：CANTEEN、DINE_IN、TAKEOUT、SHOP", required = false) String type,
            @ToolParam(description = "新地点", required = false) String location,
            @ToolParam(description = "新备注", required = false) String note,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("merchant", merchant);
        args.put("merchantId", merchantId);
        args.put("name", name);
        args.put("type", type);
        args.put("location", location);
        args.put("note", note);
        return invoker.call(context, "update_merchant", args);
    }

    @Tool(name = "update_food", description = "修改用户自己添加的菜品，只传要改的字段；只有用户明确要求修改时才调用")
    public String updateFood(
            @ToolParam(description = "原菜品名称") String name,
            @ToolParam(description = "所属商户，同名菜在多家店时必传", required = false) String merchant,
            @ToolParam(description = "菜品 id，已知时优先传", required = false) Long foodId,
            @ToolParam(description = "新菜名", required = false) String newName,
            @ToolParam(description = "新价格，单位元", required = false) BigDecimal price,
            @ToolParam(description = "新适用餐次：1 早餐、2 午餐、3 晚餐、4 加餐", required = false) List<Integer> mealTypes,
            @ToolParam(description = "SINGLE 单品或 COMBO 套餐", required = false) String kind,
            @ToolParam(description = "新标签", required = false) String tags,
            @ToolParam(description = "新描述", required = false) String description,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("name", name);
        args.put("merchant", merchant);
        args.put("foodId", foodId);
        args.put("newName", newName);
        args.put("price", price);
        args.put("mealTypes", mealTypes);
        args.put("kind", kind);
        args.put("tags", tags);
        args.put("description", description);
        return invoker.call(context, "update_food", args);
    }

    @Tool(name = "delete_merchant", description = "删除用户自己添加的商户，商户下还有菜品时会失败；只有用户明确要求删除时才调用")
    public String deleteMerchant(
            @ToolParam(description = "商户名", required = false) String merchant,
            @ToolParam(description = "商户 id，已知时优先传", required = false) Long merchantId,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("merchant", merchant);
        args.put("merchantId", merchantId);
        return invoker.call(context, "delete_merchant", args);
    }

    @Tool(name = "delete_food", description = "删除用户自己添加的菜品；只有用户明确要求删除时才调用")
    public String deleteFood(
            @ToolParam(description = "菜品名称") String name,
            @ToolParam(description = "所属商户，同名菜在多家店时必传", required = false) String merchant,
            @ToolParam(description = "菜品 id，已知时优先传", required = false) Long foodId,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("name", name);
        args.put("merchant", merchant);
        args.put("foodId", foodId);
        return invoker.call(context, "delete_food", args);
    }
}

# 关于 Taffy-Java

Taffy-Java 是一个可嵌入的布局引擎。它不是 UI 框架，也不做任何绘制。

它只做一件事：**根据样式（`TaffyStyle`）计算盒子的尺寸与位置（`Layout`）**，把结果交给渲染系统。

## 快速开始

Gradle：

```groovy
implementation("dev.vfyjxf:taffy:1.2.0")
```

Maven：

```xml
<dependency>
  <groupId>dev.vfyjxf</groupId>
  <artifactId>taffy</artifactId>
  <version>1.2.0</version>
</dependency>
```

如果不想引入 `fastutil` 传递依赖，可以使用把 `fastutil` 重定位进包内的 `all` 分类器：

```groovy
implementation("dev.vfyjxf:taffy:1.2.0:all")
```

可运行的最小示例（Java 17）：

```java
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;

public class QuickStart {
    public static void main(String[] args) {
        TaffyTree tree = new TaffyTree();

        TaffyStyle item = TaffyStyle.builder().size(100f, 50f).build();
        NodeId a = tree.newLeaf(item);
        NodeId b = tree.newLeaf(item);

        TaffyStyle rootStyle = TaffyStyle.builder()
            .display(TaffyDisplay.FLEX)
            .gap(0f, 10f)
            .build();
        NodeId root = tree.newWithChildren(rootStyle, a, b);

        tree.computeLayout(root, new TaffySize<>(
            AvailableSpace.definite(800f),
            AvailableSpace.definite(600f)
        ));

        Layout lb = tree.getLayout(b);
        System.out.println("b.x = " + lb.location().x); // 110.0
    }
}
```

## 布局一棵树

每个盒子对应一个节点（`NodeId`），节点组成一棵树：树上保存布局输入（style/measure/结构），布局输出写回到每个节点的 `Layout`。

### 构建节点树

- 叶子节点：`newLeaf(style)`
- 带测量的叶子节点（文本/图片等）：`newLeafWithMeasure(style, measureFunc)` 或 `setMeasureFunc(node, func)`
- 容器节点：`newWithChildren(style, ...)`，或先建节点再通过 `addChild / setChildren` 组装

> **NOTE**
>
> `getChildren(parent)` 返回不可修改的列表快照。结构变更请使用 `addChild / insertChildAtIndex / setChildren / removeChild`；`addChild` 跨父移动时会自动从旧父节点移除。

### 执行布局

布局计算在整棵树上一次性完成：

- 使用 `computeLayout(root, availableSpace)`
- `availableSpace` 表示根节点可用空间（通常来自视口/窗口大小）

```java
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(viewportWidth),
    AvailableSpace.definite(viewportHeight)
));
```

若某个轴允许“无限扩展”，可传入 `AvailableSpace.maxContent()`（语义上类似不设上限）。

### 读取布局结果

布局结果写回每个节点：

- 位置：`Layout.location()`（相对父节点的偏移）
- 尺寸：`Layout.size()`
- 以及解析后的 margin/border/padding 等

#### 增量消费：`hasNewLayout` / `needsVisit`

渲染集成通常只关心“本轮有哪些节点需要更新”。

- `hasNewLayout(node)`：节点在最近一次布局中被写入过结果
- `hasDirtyDescendant(node)`：任一后代有新的布局
- `needsVisit(node)`：当前节点或后代需要处理
- `acknowledgeLayout(node)`：确认当前节点已消费
- `acknowledgeSubtree(node)`：确认当前节点并清除后代脏标记（自底向上调用）

```java
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(viewportWidth),
    AvailableSpace.definite(viewportHeight)
));

void processLayout(TaffyTree tree, NodeId node) {
    if (!tree.needsVisit(node)) return;
    if (tree.hasNewLayout(node)) {
        Layout layout = tree.getLayout(node);
        // 提交给渲染器
    }
    for (NodeId child : tree.getChildren(node)) {
        processLayout(tree, child);
    }
    tree.acknowledgeSubtree(node);
}
```

> **NOTE**
>
> 默认开启像素取整时，`computeLayout` 会写入整棵子树，因此 `hasNewLayout` 对整棵树为真。需要精确判断时，请关闭取整或自行比较 `Layout`。
>
> `hasUnconsumedLayout(node)` 已弃用，请使用 `hasNewLayout(node)`。

## 样式

### 默认值

`TaffyStyle` 的默认值会直接影响布局结果。特别注意：

- `display` 默认是 `FLEX`（`TaffyDisplay.DEFAULT`）
- `boxSizing` 默认是 `BORDER_BOX`
- `position` 默认是 `RELATIVE`，`inset` 默认是 `AUTO`
- `direction` 默认是 `INHERIT`

需要 Block 或 Grid 布局时必须显式设置。

### 用 Builder 组装样式

`TaffyStyle` 的字段是 public 的，可以直接 new 后赋值；但常用属性用 Builder 更短：

```java
TaffyStyle row = TaffyStyle.builder()
    .display(TaffyDisplay.FLEX)
    .size(300f, 200f)
    .padding(16f)
    .gap(0f, 8f)
    .build();

TaffyStyle grid = TaffyStyle.builder()
    .display(TaffyDisplay.GRID)
    .gridTemplateColumns(List.of(TrackSizingFunction.fixed(100f), TrackSizingFunction.fixed(100f)))
    .build();
```

Builder 覆盖尺寸、间距、Flex 和 Grid 等高频属性；其余属性仍可直接赋值。`style.toBuilder()` 会基于当前样式副本继续修改。

### 百分比表示

`TaffyDimension.percent(x)` / `LengthPercentage.percent(x)` 使用 0.0 ~ 1.0 的比例，不是 0 ~ 100。

```java
TaffyDimension.percent(0.5f); // 50%
```

### 变更提交（不要让树猜）

`setStyle` 是提交边界：树保存的是样式快照，之后修改传入的对象不会生效。

`getStyle` 返回的同样是副本。推荐的写法：

```java
TaffyStyle style = tree.getStyle(node).toBuilder()
    .flexGrow(1.0f)
    .build();
tree.setStyle(node, style);
```

`setStyle(node, null)` 会抛出 `NullPointerException`。只有无法通过 `setStyle` 表达的变化（例如测量函数内部状态变化）才需要显式 `markDirty(node)`。

### rounding（像素栅格对齐）

`TaffyTree` 默认开启 rounding。需要保留小数坐标时可关闭。

```java
TaffyTree tree = new TaffyTree();
// tree.disableRounding();
```

### 内容驱动尺寸与 `MeasureFunc`

Taffy-Java 不负责文本排版与测量。对于文本/图片等“尺寸由内容决定”的叶子节点，`MeasureFunc` 只回答一个问题：**在约束下应该是多少宽/高**。

`MeasureFunc` 的 `known` 参数在未知轴上为 `Float.NaN`，返回的尺寸同样由引擎做最终约束。

> **WARNING**
>
> `MeasureFunc` 不应尝试做布局（对齐/换行/分配空间）。它只返回尺寸；位置与分配由引擎负责。

## 示例

### 示例 1：Flex 行布局

```java
TaffyTree tree = new TaffyTree();

TaffyStyle childStyle = TaffyStyle.builder()
    .size(100f, 50f)
    .build();

NodeId a = tree.newLeaf(childStyle);
NodeId b = tree.newLeaf(childStyle);

TaffyStyle rootStyle = TaffyStyle.builder()
    .display(TaffyDisplay.FLEX)
    .flexDirection(FlexDirection.ROW)
    .gap(0f, 10f)
    .build();

NodeId root = tree.newWithChildren(rootStyle, a, b);
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(800f),
    AvailableSpace.definite(600f)
));

Layout la = tree.getLayout(a);
Layout lb = tree.getLayout(b);
```

### 示例 2：绝对定位（`position` + `inset`）

```java
TaffyTree tree = new TaffyTree();

TaffyStyle rootStyle = TaffyStyle.builder()
    .display(TaffyDisplay.BLOCK)
    .size(300f, 200f)
    .build();
NodeId root = tree.newLeaf(rootStyle);

TaffyStyle abs = new TaffyStyle();
abs.position = TaffyPosition.ABSOLUTE;
abs.inset = new TaffyRect<>(
    LengthPercentageAuto.length(10f),
    LengthPercentageAuto.AUTO,
    LengthPercentageAuto.length(20f),
    LengthPercentageAuto.AUTO
);
abs.size = new TaffySize<>(TaffyDimension.length(50f), TaffyDimension.length(40f));
NodeId child = tree.newLeaf(abs);

tree.setChildren(root, child);
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(300f),
    AvailableSpace.definite(200f)
));

Layout lc = tree.getLayout(child);
```

### 示例 3：带测量的叶子节点（文本/图片）

```java
MeasureFunc measureText = (known, space) -> {
    float w = (!Float.isNaN(known.width)) ? known.width : 100f;
    float h = (!Float.isNaN(known.height)) ? known.height : 20f;
    return new FloatSize(w, h);
};

TaffyTree tree = new TaffyTree();
TaffyStyle textStyle = TaffyStyle.builder().build();
NodeId text = tree.newLeafWithMeasure(textStyle, measureText);

TaffyStyle rootStyle = TaffyStyle.builder().display(TaffyDisplay.BLOCK).build();
NodeId root = tree.newWithChildren(rootStyle, text);

tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(800f),
    AvailableSpace.definite(600f)
));
Layout lt = tree.getLayout(text);
```

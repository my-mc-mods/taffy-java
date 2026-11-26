# About Taffy-Java

Taffy-Java is an embeddable layout engine. It is not a UI framework and does not draw anything.

Its responsibility is simple: **compute the size and position of boxes** from input styles (`TaffyStyle`), then provide per-node results via `Layout`.

## Quick start

Gradle:

```groovy
implementation("dev.vfyjxf:taffy:1.2.0")
```

Maven:

```xml
<dependency>
  <groupId>dev.vfyjxf</groupId>
  <artifactId>taffy</artifactId>
  <version>1.2.0</version>
</dependency>
```

To avoid the `fastutil` transitive dependency, use the `all` classifier, which relocates it into the jar:

```groovy
implementation("dev.vfyjxf:taffy:1.2.0:all")
```

Minimal runnable example (Java 17):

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

## Laying out a tree

Each box is represented by a node (`NodeId`). Nodes form a tree that stores layout inputs (style/measure/structure) and receives layout outputs (`Layout`).

### Building a tree

- Leaf node: `newLeaf(style)`
- Measured leaf (text/images): `newLeafWithMeasure(style, measureFunc)` or `setMeasureFunc(node, func)`
- Container node: `newWithChildren(style, ...)`, or assemble via `addChild / setChildren`

> **NOTE**
>
> `getChildren(parent)` returns an unmodifiable snapshot. Change structure via `addChild / insertChildAtIndex / setChildren / removeChild`; `addChild` detaches the child from its previous parent automatically.

### Running layout

Layout is computed for the whole tree at once:

- `computeLayout(root, availableSpace)`
- `availableSpace` describes the space available to the root (typically the viewport/window)

```java
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(viewportWidth),
    AvailableSpace.definite(viewportHeight)
));
```

If an axis is allowed to grow "unbounded", pass `AvailableSpace.maxContent()` for that axis.

### Reading layout results

Results are written back to each node:

- `Layout.location()` (offset relative to the parent)
- `Layout.size()`
- resolved margin/border/padding values

#### Incremental consumption: `hasNewLayout` / `needsVisit`

- `hasNewLayout(node)`: this node's layout was written during the latest computation
- `hasDirtyDescendant(node)`: some descendant has a new layout
- `needsVisit(node)`: this node or a descendant needs attention
- `acknowledgeLayout(node)`: mark this node's layout as consumed
- `acknowledgeSubtree(node)`: mark consumed and clear dirty-descendant flags (bottom-up)

```java
tree.computeLayout(root, new TaffySize<>(
    AvailableSpace.definite(viewportWidth),
    AvailableSpace.definite(viewportHeight)
));

void processLayout(TaffyTree tree, NodeId node) {
    if (!tree.needsVisit(node)) return;
    if (tree.hasNewLayout(node)) {
        Layout layout = tree.getLayout(node);
        // push to the renderer
    }
    for (NodeId child : tree.getChildren(node)) {
        processLayout(tree, child);
    }
    tree.acknowledgeSubtree(node);
}
```

> **NOTE**
>
> With pixel rounding enabled (the default), `computeLayout` writes the whole subtree, so `hasNewLayout` is true for every node. Disable rounding or compare `Layout` values yourself if you need an exact "changed" signal.
>
> `hasUnconsumedLayout(node)` is deprecated; use `hasNewLayout(node)`.

## Styling

### Default styles (important)

`TaffyStyle` defaults directly affect layout results. In particular:

- `display` defaults to `FLEX` (`TaffyDisplay.DEFAULT`)
- `boxSizing` defaults to `BORDER_BOX`
- `position` defaults to `RELATIVE`, and `inset` defaults to `AUTO`
- `direction` defaults to `INHERIT`

Set `display` explicitly when you need block or grid layout.

### Building styles with the builder

`TaffyStyle` fields are public, so you can `new` one and assign fields directly. For the common properties the builder is shorter:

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

The builder covers sizes, spacing, flex and grid properties; everything else can still be assigned directly. `style.toBuilder()` continues from a copy of the current style.

### Percent representation

`TaffyDimension.percent(x)` / `LengthPercentage.percent(x)` take a 0.0 ~ 1.0 fraction, not 0 ~ 100.

```java
TaffyDimension.percent(0.5f); // 50%
```

### Mutations: commit through `setStyle`

`setStyle` is the commit boundary: the tree stores a snapshot, so mutating the object you passed afterwards has no effect.

`getStyle` also returns a copy. Recommended:

```java
TaffyStyle style = tree.getStyle(node).toBuilder()
    .flexGrow(1.0f)
    .build();
tree.setStyle(node, style);
```

`setStyle(node, null)` throws `NullPointerException`. Use `markDirty(node)` only for changes that cannot go through `setStyle`, such as mutable state inside a measure function.

### Rounding (pixel grid alignment)

Rounding is enabled by default. Disable it only if the renderer intentionally consumes sub-pixel values.

```java
TaffyTree tree = new TaffyTree();
// tree.disableRounding();
```

### Content-sized leaves and `MeasureFunc`

Taffy-Java does not shape or measure text. For content-sized leaves, `MeasureFunc` answers one question: **what intrinsic width/height should this node have under constraints**.

The `known` argument is `Float.NaN` on unknown axes, and the engine still applies final constraints to the returned size.

> **WARNING**
>
> `MeasureFunc` should not perform layout (alignment/line breaking/space distribution). It returns a size; placement is handled by the engine.

## Examples

### Example 1: flex row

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

### Example 2: absolute positioning (`position` + `inset`)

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

### Example 3: measured leaf (`MeasureFunc`) for text/images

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

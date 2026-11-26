package dev.vfyjxf.taffy;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffyRect;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.LengthPercentage;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyDirection;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyPosition;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.style.TrackSizingFunction;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyException;
import dev.vfyjxf.taffy.tree.TaffyTree;
import dev.vfyjxf.taffy.util.MeasureFunc;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P0AuditRegressionTest {

    private static final float EPSILON = 0.001f;

    private static TaffyStyle sized(TaffyDisplay display, float width, float height) {
        TaffyStyle style = new TaffyStyle();
        style.display = display;
        style.size = new TaffySize<>(TaffyDimension.length(width), TaffyDimension.length(height));
        return style;
    }

    private static TaffySize<AvailableSpace> definite(float width, float height) {
        return new TaffySize<>(AvailableSpace.definite(width), AvailableSpace.definite(height));
    }

    @Test
    void addChildDetachesFromPreviousParent() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(new TaffyStyle());
        NodeId oldParent = tree.newWithChildren(new TaffyStyle(), child);
        NodeId newParent = tree.newLeaf(new TaffyStyle());

        tree.addChild(newParent, child);

        assertTrue(tree.getChildren(oldParent).isEmpty());
    }

    @Test
    void newWithChildrenDetachesFromPreviousParent() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(new TaffyStyle());
        NodeId oldParent = tree.newWithChildren(new TaffyStyle(), child);

        tree.newWithChildren(new TaffyStyle(), child);

        assertTrue(tree.getChildren(oldParent).isEmpty());
    }

    @Test
    void replacingChildWithItselfIsANoOp() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(new TaffyStyle());
        NodeId parent = tree.newWithChildren(new TaffyStyle(), child);

        tree.replaceChildAtIndex(parent, 0, child);

        assertEquals(parent, tree.getParent(child));
    }

    @Test
    void duplicateSetChildrenFailsWithoutChangingTree() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(new TaffyStyle());
        NodeId parent = tree.newWithChildren(new TaffyStyle(), child);

        assertThrows(TaffyException.class, () -> tree.setChildren(parent, child, child));

        assertEquals(List.of(child), tree.getChildren(parent));
    }

    @Test
    void ancestorCycleFailsWithoutChangingTree() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(new TaffyStyle());
        NodeId parent = tree.newWithChildren(new TaffyStyle(), child);

        assertThrows(TaffyException.class, () -> tree.addChild(child, parent));

        assertEquals(parent, tree.getParent(child));
    }

    @Test
    void publicChildrenAreAnUnmodifiableSnapshot() {
        TaffyTree tree = new TaffyTree();
        NodeId first = tree.newLeaf(new TaffyStyle());
        NodeId second = tree.newLeaf(new TaffyStyle());
        NodeId parent = tree.newWithChildren(new TaffyStyle(), first);
        List<NodeId> snapshot = tree.getChildren(parent);

        tree.addChild(parent, second);

        assertEquals(List.of(first), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.clear());
    }

    @Test
    void removeInvalidatesFormerParentLayout() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(sized(TaffyDisplay.FLEX, 40f, 10f));
        TaffyStyle parentStyle = new TaffyStyle();
        parentStyle.display = TaffyDisplay.BLOCK;
        NodeId parent = tree.newWithChildren(parentStyle, child);
        tree.computeLayout(parent, TaffySize.maxContent());

        tree.remove(child);
        tree.computeLayout(parent, TaffySize.maxContent());

        assertEquals(0f, tree.getLayout(parent).size().width, EPSILON);
    }

    @Test
    void clearCacheDoesNotPreventAncestorDirtyPropagation() {
        TaffyTree tree = new TaffyTree();
        NodeId child = tree.newLeaf(sized(TaffyDisplay.FLEX, 20f, 10f));
        TaffyStyle parentStyle = new TaffyStyle();
        parentStyle.display = TaffyDisplay.BLOCK;
        NodeId parent = tree.newWithChildren(parentStyle, child);
        tree.computeLayout(parent, TaffySize.maxContent());

        tree.clearCache(child);
        tree.setStyle(child, sized(TaffyDisplay.FLEX, 50f, 10f));
        tree.computeLayout(parent, TaffySize.maxContent());

        assertEquals(50f, tree.getLayout(parent).size().width, EPSILON);
    }

    @Test
    void cacheIncludesAvailableSpaceWhenWidthIsKnown() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle style = new TaffyStyle();
        style.display = TaffyDisplay.BLOCK;
        style.size = new TaffySize<>(TaffyDimension.length(100f), TaffyDimension.auto());
        style.padding = new TaffyRect<>(
            LengthPercentage.ZERO,
            LengthPercentage.ZERO,
            LengthPercentage.ZERO,
            LengthPercentage.percent(0.1f)
        );
        NodeId root = tree.newLeaf(style);
        tree.computeLayout(root, definite(200f, 100f));

        tree.computeLayout(root, definite(300f, 100f));

        assertEquals(30f, tree.getLayout(root).size().height, EPSILON);
    }

    @Test
    void cacheIncludesInheritedDirection() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle rootStyle = sized(TaffyDisplay.BLOCK, 100f, 25f);
        rootStyle.direction = TaffyDirection.LTR;
        NodeId leaf = tree.newLeaf(sized(TaffyDisplay.FLEX, 25f, 25f));
        NodeId container = tree.newWithChildren(sized(TaffyDisplay.FLEX, 100f, 25f), leaf);
        NodeId root = tree.newWithChildren(rootStyle, container);
        tree.computeLayout(root, definite(100f, 25f));

        rootStyle.direction = TaffyDirection.RTL;
        tree.setStyle(root, rootStyle);
        tree.computeLayout(root, definite(100f, 25f));

        assertEquals(75f, tree.getLayout(leaf).location().x, EPSILON);
    }

    @Test
    void cacheIncludesDefaultMeasureIdentity() {
        TaffyTree tree = new TaffyTree();
        NodeId leaf = tree.newLeaf(new TaffyStyle());
        MeasureFunc first = (known, available) -> new FloatSize(20f, 10f);
        MeasureFunc second = (known, available) -> new FloatSize(40f, 10f);
        tree.computeLayoutWithMeasure(leaf, TaffySize.maxContent(), first);

        tree.computeLayoutWithMeasure(leaf, TaffySize.maxContent(), second);

        assertEquals(40f, tree.getLayout(leaf).size().width, EPSILON);
    }

    @Test
    void styleCopyPreservesFlexShorthand() {
        TaffyStyle style = new TaffyStyle();
        style.setFlex(2f);

        TaffyStyle copy = style.copy();

        assertEquals(2f, copy.getEffectiveFlexGrow(), EPSILON);
    }

    @Test
    void emptyGridUsesExplicitTracks() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle style = new TaffyStyle();
        style.display = TaffyDisplay.GRID;
        style.gridTemplateColumns = List.of(TrackSizingFunction.fixed(50f));
        style.gridTemplateRows = List.of(TrackSizingFunction.fixed(30f));
        NodeId grid = tree.newLeaf(style);

        tree.computeLayout(grid, TaffySize.maxContent());

        assertEquals(new FloatSize(50f, 30f), tree.getLayout(grid).size());
    }

    @Test
    void rtlBlockAbsoluteStaticPositionSubtractsChildWidth() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle parentStyle = sized(TaffyDisplay.BLOCK, 200f, 100f);
        parentStyle.direction = TaffyDirection.RTL;
        TaffyStyle childStyle = sized(TaffyDisplay.FLEX, 40f, 20f);
        childStyle.position = TaffyPosition.ABSOLUTE;
        NodeId child = tree.newLeaf(childStyle);
        NodeId parent = tree.newWithChildren(parentStyle, child);

        tree.computeLayout(parent, definite(200f, 100f));

        assertEquals(160f, tree.getLayout(child).location().x, EPSILON);
    }

    @Test
    void knownLeafDimensionsAreClampedByMaxSize() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle style = new TaffyStyle();
        style.display = TaffyDisplay.BLOCK;
        style.size = new TaffySize<>(TaffyDimension.auto(), TaffyDimension.length(10f));
        style.maxSize = new TaffySize<>(TaffyDimension.length(100f), TaffyDimension.auto());
        NodeId leaf = tree.newLeaf(style);

        tree.computeLayout(leaf, definite(200f, 100f));

        assertEquals(100f, tree.getLayout(leaf).size().width, EPSILON);
    }

    @Test
    void aspectRatioCannotBypassLeafMaxSize() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle style = new TaffyStyle();
        style.aspectRatio = 1f;
        style.maxSize = new TaffySize<>(TaffyDimension.auto(), TaffyDimension.length(30f));
        NodeId leaf = tree.newLeafWithMeasure(style, (known, available) -> new FloatSize(100f, 10f));

        tree.computeLayout(leaf, TaffySize.maxContent());

        assertEquals(30f, tree.getLayout(leaf).size().height, EPSILON);
    }
}

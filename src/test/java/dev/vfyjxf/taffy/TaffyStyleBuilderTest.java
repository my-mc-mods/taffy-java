package dev.vfyjxf.taffy;

import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class TaffyStyleBuilderTest {

    @Test
    void buildsFlexRowWithPaddingAndGap() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle firstStyle = TaffyStyle.builder().size(40f, 20f).build();
        TaffyStyle secondStyle = TaffyStyle.builder().size(30f, 20f).build();
        NodeId first = tree.newLeaf(firstStyle);
        NodeId second = tree.newLeaf(secondStyle);

        TaffyStyle parentStyle = TaffyStyle.builder()
            .display(TaffyDisplay.FLEX)
            .flexDirection(FlexDirection.ROW)
            .size(200f, 60f)
            .padding(10f)
            .gap(0f, 5f)
            .build();
        NodeId parent = tree.newWithChildren(parentStyle, first, second);

        tree.computeLayout(parent, new TaffySize<>(
            AvailableSpace.definite(200f),
            AvailableSpace.definite(60f)
        ));

        Layout parentLayout = tree.getLayout(parent);
        Layout firstLayout = tree.getLayout(first);
        Layout secondLayout = tree.getLayout(second);
        assertEquals(200f, parentLayout.size().width, 0.001f);
        assertEquals(60f, parentLayout.size().height, 0.001f);
        assertEquals(10f, firstLayout.location().x, 0.001f);
        assertEquals(10f, firstLayout.location().y, 0.001f);
        assertEquals(40f, firstLayout.size().width, 0.001f);
        assertEquals(20f, firstLayout.size().height, 0.001f);
        assertEquals(55f, secondLayout.location().x, 0.001f);
        assertEquals(10f, secondLayout.location().y, 0.001f);
        assertEquals(30f, secondLayout.size().width, 0.001f);
        assertEquals(20f, secondLayout.size().height, 0.001f);
    }

    @Test
    void toBuilderDoesNotMutateOriginalAndPreservesCopiedFields() {
        TaffyStyle original = TaffyStyle.builder()
            .display(TaffyDisplay.FLEX)
            .size(100f, 50f)
            .build();
        original.setFlex(2f);

        TaffyStyle modified = original.toBuilder().size(200f, 75f).build();

        assertNotSame(original, modified);
        assertNotSame(original.size, modified.size);
        assertEquals(100f, original.size.width.getValue(), 0.001f);
        assertEquals(50f, original.size.height.getValue(), 0.001f);
        assertEquals(200f, modified.size.width.getValue(), 0.001f);
        assertEquals(75f, modified.size.height.getValue(), 0.001f);
        assertEquals(2f, original.flex, 0.001f);
        assertEquals(2f, modified.flex, 0.001f);
        assertEquals(TaffyDisplay.FLEX, modified.display);
    }
}

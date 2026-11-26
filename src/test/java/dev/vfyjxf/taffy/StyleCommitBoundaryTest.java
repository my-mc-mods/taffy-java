package dev.vfyjxf.taffy;

import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.TaffyDimension;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StyleCommitBoundaryTest {

    private static final float EPSILON = 0.001f;

    private static TaffyStyle sized(float width) {
        TaffyStyle style = new TaffyStyle();
        style.size = new TaffySize<>(TaffyDimension.length(width), TaffyDimension.length(10f));
        return style;
    }

    @Test
    void newLeafSnapshotsInputStyle() {
        TaffyTree tree = new TaffyTree();
        TaffyStyle style = sized(20f);
        NodeId node = tree.newLeaf(style);

        style.size.width = TaffyDimension.length(80f);
        tree.computeLayout(node, TaffySize.maxContent());

        assertEquals(20f, tree.getLayout(node).size().width, EPSILON);
    }

    @Test
    void styleChangesTakeEffectOnlyAfterSetStyle() {
        TaffyTree tree = new TaffyTree();
        NodeId node = tree.newLeaf(sized(20f));
        TaffyStyle style = tree.getStyle(node);

        style.size.width = TaffyDimension.length(60f);
        tree.computeLayout(node, TaffySize.maxContent());
        assertEquals(20f, tree.getLayout(node).size().width, EPSILON);

        tree.setStyle(node, style);
        style.size.width = TaffyDimension.length(90f);
        tree.computeLayout(node, TaffySize.maxContent());

        assertEquals(60f, tree.getLayout(node).size().width, EPSILON);
    }

    @Test
    void setStyleRejectsNull() {
        TaffyTree tree = new TaffyTree();
        NodeId node = tree.newLeaf(new TaffyStyle());

        NullPointerException exception = assertThrows(
            NullPointerException.class,
            () -> tree.setStyle(node, null)
        );

        assertEquals("style must not be null", exception.getMessage());
    }
}

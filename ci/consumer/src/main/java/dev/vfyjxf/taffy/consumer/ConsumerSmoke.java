package dev.vfyjxf.taffy.consumer;

import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.TaffyDisplay;
import dev.vfyjxf.taffy.style.TaffyStyle;
import dev.vfyjxf.taffy.tree.Layout;
import dev.vfyjxf.taffy.tree.NodeId;
import dev.vfyjxf.taffy.tree.TaffyTree;

import java.util.Locale;

public final class ConsumerSmoke {
    private ConsumerSmoke() {
    }

    public static void main(String[] args) {
        TaffyTree tree = new TaffyTree();
        TaffyStyle item = TaffyStyle.builder().size(100f, 50f).build();
        NodeId first = tree.newLeaf(item);
        NodeId second = tree.newLeaf(item);
        TaffyStyle rootStyle = TaffyStyle.builder()
            .display(TaffyDisplay.FLEX)
            .gap(0f, 10f)
            .build();
        NodeId root = tree.newWithChildren(rootStyle, first, second);

        tree.computeLayout(root, new TaffySize<>(
            AvailableSpace.definite(800f),
            AvailableSpace.definite(600f)
        ));

        Layout rootLayout = tree.getLayout(root);
        Layout secondLayout = tree.getLayout(second);
        assertFloat(110f, secondLayout.location().x, "second.x");
        assertFloat(0f, secondLayout.location().y, "second.y");
        assertFloat(100f, secondLayout.size().width, "second.width");
        assertFloat(50f, secondLayout.size().height, "second.height");

        System.out.printf(
            Locale.ROOT,
            "consumed=%s root=%.1fx%.1f second=(%.1f,%.1f) %.1fx%.1f%n",
            args[0],
            rootLayout.size().width,
            rootLayout.size().height,
            secondLayout.location().x,
            secondLayout.location().y,
            secondLayout.size().width,
            secondLayout.size().height
        );
    }

    private static void assertFloat(float expected, float actual, String label) {
        if (Float.compare(expected, actual) != 0) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}

package dev.aika.taffy;

import dev.aika.taffy.geometry.TaffySize;
import dev.aika.taffy.style.AlignContent;
import dev.aika.taffy.style.TaffyDimension;
import dev.aika.taffy.style.TaffyStyle;
import dev.aika.taffy.tree.Layout;
import dev.aika.taffy.tree.NodeId;
import dev.aika.taffy.tree.TaffyTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Rounding tests ported from taffy/tests/rounding.rs
 * These tests verify that layout rounding doesn't create visual gaps.
 */
public class RoundingTest {

    private static final float EPSILON = 0.001f;

    @Test
    @DisplayName("rounding_doesnt_leave_gaps")
    void roundingDoesntLeaveGaps() {
        TaffyTree tree = new TaffyTree();
        
        TaffySize<TaffyDimension> squareSize = new TaffySize<>(TaffyDimension.length(100.3f), TaffyDimension.length(100.3f));
        
        TaffyStyle childAStyle = new TaffyStyle();
        childAStyle.size = squareSize;
        NodeId childA = tree.newLeaf(childAStyle);
        
        TaffyStyle childBStyle = new TaffyStyle();
        childBStyle.size = squareSize;
        NodeId childB = tree.newLeaf(childBStyle);
        
        TaffyStyle rootStyle = new TaffyStyle();
        rootStyle.size = new TaffySize<>(TaffyDimension.length(963.3333f), TaffyDimension.length(1000.0f));
        rootStyle.justifyContent = AlignContent.CENTER;
        NodeId root = tree.newWithChildren(rootStyle, childA, childB);
        
        tree.computeLayout(root, TaffySize.maxContent());
        
        Layout layoutA = tree.getLayout(childA);
        Layout layoutB = tree.getLayout(childB);
        
        // Child A's right edge should meet child B's left edge exactly (no gap)
        float childARight = layoutA.location().x + layoutA.size().width;
        float childBLeft = layoutB.location().x;
        
        assertEquals(childARight, childBLeft, EPSILON, 
            "Gap detected between siblings: childA right edge (" + childARight + 
            ") should equal childB left edge (" + childBLeft + ")");
    }
}

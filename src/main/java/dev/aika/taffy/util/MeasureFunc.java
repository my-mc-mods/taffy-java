package dev.aika.taffy.util;

import dev.aika.taffy.geometry.FloatSize;
import dev.aika.taffy.geometry.TaffySize;
import dev.aika.taffy.style.AvailableSpace;

/**
 * Functional interface for measuring leaf nodes (e.g., text content).
 */
@FunctionalInterface
public interface MeasureFunc {

    /**
     * Measures the intrinsic size of a node.
     *
     * @param knownDimensions  Known dimensions constraint (may have null values)
     * @param availableSpace   Available space constraint
     * @return The measured size of the node
     */
    FloatSize measure(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace
    );
}

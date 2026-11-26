package dev.vfyjxf.taffy.tree;

import dev.vfyjxf.taffy.geometry.FloatSize;
import dev.vfyjxf.taffy.geometry.TaffyLine;
import dev.vfyjxf.taffy.geometry.TaffySize;
import dev.vfyjxf.taffy.style.AvailableSpace;
import dev.vfyjxf.taffy.style.TaffyDirection;
import dev.vfyjxf.taffy.util.MeasureFunc;

import java.util.Arrays;

/**
 * A cache for storing the results of layout computation.
 * Uses a multi-slot caching strategy based on known dimensions and available space constraints.
 */
public final class LayoutCache {

    private static final int CACHE_SIZE = 9;
    private static final int MAX_ENTRIES_PER_SLOT = 4;

    /**
     * Cache entry for final layout
     */
    private CacheEntry<LayoutOutput> finalLayoutEntry = null;

    /**
     * Cache entries for size measurements
     */
    @SuppressWarnings("unchecked")
    private final CacheEntry<FloatSize>[] measureEntries = new CacheEntry[CACHE_SIZE];

    /**
     * Tracks if all cache entries are empty
     */
    private boolean isEmpty = true;

    /**
     * A single cache entry
     */
    private static class CacheEntry<T> {
        LayoutInput inputs;
        TaffyDirection direction;
        MeasureFunc measureFunc;
        T content;
        CacheEntry<T> next;

        CacheEntry(LayoutInput inputs, TaffyDirection direction, MeasureFunc measureFunc, T content) {
            this.inputs = inputs;
            this.direction = direction;
            this.measureFunc = measureFunc;
            this.content = content;
        }

        boolean matchesContext(LayoutInput inputs, TaffyDirection direction, MeasureFunc measureFunc) {
            return this.inputs.sizingMode() == inputs.sizingMode()
                   && this.inputs.axis() == inputs.axis()
                   && sizesEqual(this.inputs.parentSize(), inputs.parentSize())
                   && this.inputs.verticalMarginsAreCollapsible().equals(inputs.verticalMarginsAreCollapsible())
                   && this.direction == direction
                   && this.measureFunc == measureFunc;
        }

        private static boolean sizesEqual(FloatSize a, FloatSize b) {
            return floatsEqual(a.width, b.width) && floatsEqual(a.height, b.height);
        }

        private static boolean floatsEqual(float a, float b) {
            return Float.compare(a, b) == 0;
        }
    }

    /**
     * Create a new empty cache
     */
    public LayoutCache() {
    }

    /**
     * Compute the cache slot to use for the given known dimensions and available space.
     */
    private static int computeCacheSlot(FloatSize knownDimensions, TaffySize<AvailableSpace> availableSpace) {
        boolean hasKnownWidth = !Float.isNaN(knownDimensions.width);
        boolean hasKnownHeight = !Float.isNaN(knownDimensions.height);

        // Slot 0: Both known_dimensions were set
        if (hasKnownWidth && hasKnownHeight) {
            return 0;
        }

        // Slot 1-2: width but not height known_dimension was set
        if (hasKnownWidth) {
            return 1 + (availableSpace.height.isMinContent() ? 1 : 0);
        }

        // Slot 3-4: height but not width known_dimension was set
        if (hasKnownHeight) {
            return 3 + (availableSpace.width.isMinContent() ? 1 : 0);
        }

        // Slots 5-8: Neither known_dimensions were set
        boolean widthIsMinContent = availableSpace.width.isMinContent();
        boolean heightIsMinContent = availableSpace.height.isMinContent();

        if (!widthIsMinContent && !heightIsMinContent) return 5;
        if (!widthIsMinContent) return 6;
        if (!heightIsMinContent) return 7;
        return 8;
    }

    /**
     * Try to retrieve a cached result using the legacy context-free entry point.
     */
    public LayoutOutput get(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace,
        RunMode runMode
    ) {
        return get(legacyInput(knownDimensions, availableSpace, runMode), TaffyDirection.DEFAULT, null);
    }

    /**
     * Try to retrieve a cached result from the cache.
     */
    LayoutOutput get(LayoutInput inputs, TaffyDirection direction, MeasureFunc measureFunc) {
        if (isEmpty) return null;

        FloatSize knownDimensions = inputs.knownDimensions();
        TaffySize<AvailableSpace> availableSpace = inputs.availableSpace();

        // Pre-compute known dimension checks once
        float kdWidth = knownDimensions.width;
        float kdHeight = knownDimensions.height;

        if (inputs.runMode() == RunMode.PERFORM_LAYOUT) {
            if (finalLayoutEntry != null && matchesEntry(
                finalLayoutEntry, inputs, direction, measureFunc,
                kdWidth, kdHeight, availableSpace
            )) {
                return finalLayoutEntry.content;
            }
            return null;
        }

        // For ComputeSize, check all measure cache entries
        for (int i = 0; i < CACHE_SIZE; i++) {
            for (CacheEntry<FloatSize> entry = measureEntries[i]; entry != null; entry = entry.next) {
                FloatSize cachedSize = entry.content;
                if (matchesSizeEntry(
                    entry, cachedSize, inputs, direction, measureFunc,
                    kdWidth, kdHeight, availableSpace
                )) {
                    return LayoutOutput.fromOuterSize(cachedSize);
                }
            }
        }

        // Also check the final layout entry for ComputeSize
        if (finalLayoutEntry != null) {
            FloatSize cachedSize = finalLayoutEntry.content.size();
            if (matchesSizeEntry(
                finalLayoutEntry, cachedSize, inputs, direction, measureFunc,
                kdWidth, kdHeight, availableSpace
            )) {
                return LayoutOutput.fromOuterSize(cachedSize);
            }
        }

        return null;
    }

    private static boolean matchesEntry(
        CacheEntry<LayoutOutput> entry, LayoutInput inputs,
        TaffyDirection direction, MeasureFunc measureFunc,
        float kdWidth, float kdHeight,
        TaffySize<AvailableSpace> availableSpace
    ) {
        FloatSize cachedSize = entry.content.size();
        return entry.matchesContext(inputs, direction, measureFunc)
            && (floatEquals(kdWidth, entry.inputs.knownDimensions().width) || floatEquals(kdWidth, cachedSize.width))
            && (floatEquals(kdHeight, entry.inputs.knownDimensions().height) || floatEquals(kdHeight, cachedSize.height))
            && entry.inputs.availableSpace().width.isRoughlyEqual(availableSpace.width)
            && entry.inputs.availableSpace().height.isRoughlyEqual(availableSpace.height);
    }

    private static <T> boolean matchesSizeEntry(
        CacheEntry<T> entry, FloatSize cachedSize, LayoutInput inputs,
        TaffyDirection direction, MeasureFunc measureFunc,
        float kdWidth, float kdHeight,
        TaffySize<AvailableSpace> availableSpace
    ) {
        return entry.matchesContext(inputs, direction, measureFunc)
            && (floatEquals(kdWidth, entry.inputs.knownDimensions().width) || floatEquals(kdWidth, cachedSize.width))
            && (floatEquals(kdHeight, entry.inputs.knownDimensions().height) || floatEquals(kdHeight, cachedSize.height))
            && entry.inputs.availableSpace().width.isRoughlyEqual(availableSpace.width)
            && entry.inputs.availableSpace().height.isRoughlyEqual(availableSpace.height);
    }

    /**
     * Helper to compare Float values (handles NaN)
     */
    private static boolean floatEquals(float a, float b) {
        return Float.compare(a, b) == 0;
    }

    /**
     * Store a computed result using the legacy context-free entry point.
     */
    public void store(
        FloatSize knownDimensions,
        TaffySize<AvailableSpace> availableSpace,
        RunMode runMode,
        LayoutOutput layoutOutput
    ) {
        store(legacyInput(knownDimensions, availableSpace, runMode), TaffyDirection.DEFAULT, null, layoutOutput);
    }

    /**
     * Store a computed result in the cache
     */
    void store(LayoutInput inputs, TaffyDirection direction, MeasureFunc measureFunc, LayoutOutput layoutOutput) {
        isEmpty = false;

        if (inputs.runMode() == RunMode.PERFORM_LAYOUT) {
            finalLayoutEntry = new CacheEntry<>(inputs, direction, measureFunc, layoutOutput);
        } else {
            int slot = computeCacheSlot(inputs.knownDimensions(), inputs.availableSpace());
            measureEntries[slot] = prepend(
                measureEntries[slot],
                new CacheEntry<>(inputs, direction, measureFunc, layoutOutput.size())
            );
        }
    }

    private static <T> CacheEntry<T> prepend(CacheEntry<T> head, CacheEntry<T> entry) {
        entry.next = head;
        CacheEntry<T> current = entry;
        for (int i = 1; i < MAX_ENTRIES_PER_SLOT && current.next != null; i++) {
            current = current.next;
        }
        if (current.next != null) {
            current.next = null;
        }
        return entry;
    }

    private static LayoutInput legacyInput(
        FloatSize knownDimensions, TaffySize<AvailableSpace> availableSpace, RunMode runMode
    ) {
        return new LayoutInput(
            runMode,
            SizingMode.INHERENT_SIZE,
            RequestedAxis.BOTH,
            knownDimensions,
            FloatSize.none(),
            availableSpace,
            TaffyLine.FALSE
        );
    }

    /**
     * Clear all cache entries
     *
     * @return true if the cache was already empty, false if it had entries that were cleared
     */
    public boolean clear() {
        boolean wasAlreadyEmpty = isEmpty;
        finalLayoutEntry = null;
        Arrays.fill(measureEntries, null);
        isEmpty = true;
        return wasAlreadyEmpty;
    }

    /**
     * Check if the cache is empty
     */
    public boolean isEmpty() {
        return isEmpty;
    }
}

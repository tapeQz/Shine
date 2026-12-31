package com.bloom.client.selection;

public final class BloomSelectionState {
	private static final ThreadLocal<Double> BLOCK_STRENGTH = ThreadLocal.withInitial(() -> 0.0);
	private static final ThreadLocal<Double> FLUID_STRENGTH = ThreadLocal.withInitial(() -> 0.0);
	private static final java.util.concurrent.ConcurrentHashMap<Long, Double> SECTION_MAX_STRENGTH = new java.util.concurrent.ConcurrentHashMap<>();

	private BloomSelectionState() {
	}

	public static double pushBlockStrength(double strength) {
		double previous = BLOCK_STRENGTH.get();
		BLOCK_STRENGTH.set(strength);
		return previous;
	}

	public static void popBlockStrength(double previous) {
		BLOCK_STRENGTH.set(previous);
	}

	public static double getBlockStrength() {
		return BLOCK_STRENGTH.get();
	}

	public static double pushFluidStrength(double strength) {
		double previous = FLUID_STRENGTH.get();
		FLUID_STRENGTH.set(strength);
		return previous;
	}

	public static void popFluidStrength(double previous) {
		FLUID_STRENGTH.set(previous);
	}

	public static double getFluidStrength() {
		return FLUID_STRENGTH.get();
	}

	public static void noteSectionStrength(net.minecraft.core.BlockPos blockPos, double strength) {
		if (strength <= 1.0E-4) {
			return;
		}
		long sectionKey = net.minecraft.core.SectionPos.of(blockPos).asLong();
		SECTION_MAX_STRENGTH.merge(sectionKey, strength, Math::max);
	}

	public static double getSectionMaxStrength(long sectionKey) {
		return SECTION_MAX_STRENGTH.getOrDefault(sectionKey, 0.0);
	}

	public static void clearSectionStrengths() {
		SECTION_MAX_STRENGTH.clear();
	}
}

package dev.nexora.animations;

/** Frame-rate independent easing towards a target value. */
public final class Smooth {
    private float value;
    private long last = System.nanoTime();

    public float to(float target, float speed) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        value += (target - value) * (1f - (float) Math.exp(-speed * dt));
        return value;
    }
}

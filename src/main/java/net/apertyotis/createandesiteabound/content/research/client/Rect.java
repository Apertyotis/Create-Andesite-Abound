package net.apertyotis.createandesiteabound.content.research.client;

record Rect(int x, int y, int w, int h) {
    static final Rect EMPTY = new Rect(0, 0, 0, 0);

    int right() {
        return x + w;
    }

    int bottom() {
        return y + h;
    }

    int cx() {
        return x + w / 2;
    }

    int cy() {
        return y + h / 2;
    }

    boolean contains(double px, double py) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }
}

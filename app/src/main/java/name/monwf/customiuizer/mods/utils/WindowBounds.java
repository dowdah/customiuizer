package name.monwf.customiuizer.mods.utils;

public record WindowBounds(int left, int top, int right, int bottom) {
    public boolean isEmpty() {
        return right <= left || bottom <= top;
    }

    public String encode() {
        return left + "," + top + "," + right + "," + bottom;
    }

    public static WindowBounds decode(String value) {
        if (value == null) return null;
        String[] coordinates = value.split(",", -1);
        if (coordinates.length != 4) return null;
        try {
            WindowBounds result = new WindowBounds(Integer.parseInt(coordinates[0]), Integer.parseInt(coordinates[1]),
                    Integer.parseInt(coordinates[2]), Integer.parseInt(coordinates[3]));
            return result.isEmpty() ? null : result;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

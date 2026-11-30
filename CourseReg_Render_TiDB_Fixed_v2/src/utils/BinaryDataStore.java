package utils;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Lưu và đọc đối tượng Java bằng file nhị phân. */
public final class BinaryDataStore {
    private BinaryDataStore() {}

    public static void save(Serializable data, String filePath) {
        Path path = Paths.get(filePath);
        try {
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(path))) {
                output.writeObject(data);
                output.flush();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không thể ghi file nhị phân " + filePath + ": " + e.getMessage(), e);
        }
    }

    public static <T> T load(String filePath, Class<T> type) {
        Path path = Paths.get(filePath);
        if (!Files.exists(path)) return null;
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(path))) {
            Object data = input.readObject();
            if (!type.isInstance(data)) {
                throw new IllegalStateException("Kiểu dữ liệu trong file không đúng: " + filePath);
            }
            return type.cast(data);
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Không thể đọc file nhị phân " + filePath + ": " + e.getMessage(), e);
        }
    }
}

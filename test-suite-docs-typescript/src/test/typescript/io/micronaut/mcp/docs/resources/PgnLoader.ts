import { ResourceLoader } from "java:io.micronaut.core.io";
import { Singleton } from "java:jakarta.inject";
import type { int } from "micronaut";

@Singleton
export class PgnLoader {

    constructor(private readonly resourceLoader: ResourceLoader) {
    }

    loadPgn(round: int): string | null {
        return this.loadPath(`classpath:fidewwc2024/round_${round}.pgn`);
    }

    loadPath(path: string): string | null {
        const data = this.read(path);
        return data === null ? null : new TextDecoder().decode(data);
    }

    read(path: string): Uint8Array | null {
        const inputStream = this.resourceLoader.getResourceAsStream(path).orElse(null);
        if (inputStream === null) {
            return null;
        }
        try {
            return new Uint8Array(inputStream.readAllBytes());
        } finally {
            inputStream.close();
        }
    }
}

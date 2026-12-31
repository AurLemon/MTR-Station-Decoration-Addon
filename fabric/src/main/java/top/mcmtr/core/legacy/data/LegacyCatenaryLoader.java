package top.mcmtr.core.legacy.data;

import org.mtr.core.data.Position;
import org.mtr.core.simulation.FileLoader;
import org.mtr.core.tool.Angle;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet;
import top.mcmtr.core.MSDMain;
import top.mcmtr.core.data.Catenary;
import top.mcmtr.core.data.CatenaryType;
import top.mcmtr.core.data.OffsetPosition;
import top.mcmtr.core.data.RigidCatenary;

import java.io.IOException;
import org.mtr.core.serializer.MessagePackReader;
import org.mtr.libraries.org.msgpack.core.MessagePack;
import java.nio.file.LinkOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class LegacyCatenaryLoader {
    private static final String KEY_CATENARIES = "catenaries";
    private static final String KEY_RIGID_CATENARIES = "rigid_catenaries";
    private static final String KEY_TRANS_CATENARIES = "trans_catenaries";

    // Read the retired format without FileLoader's malformed-file deletion. Only retire
    // the source directory after the current loader has persisted the converted wires.
    public static void migrateTransCatenary(Path savePath, ObjectArraySet<Catenary> catenaries, FileLoader<Catenary> loader) {
        final Path source = savePath.resolve(KEY_TRANS_CATENARIES);
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try {
            final Map<String, Catenary> pending = new HashMap<>();
            final Map<String, Catenary> converted = new HashMap<>();
            // Keep the first MessagePack object, as in MTR 3. Old files can have trailing bytes.
            try (java.util.stream.Stream<Path> files = Files.walk(source)) {
                for (Path file : (Iterable<Path>) files::iterator) {
                    if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                        throw new IOException("Unexpected transition entry " + file);
                    }
                    try (java.io.InputStream input = Files.newInputStream(file);
                         org.mtr.libraries.org.msgpack.core.MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(input)) {
                        final MessagePackReader reader = new MessagePackReader(unpacker);
                        final LegacyTransCatenaryNode node = new LegacyTransCatenaryNode(reader);
                        if (!Long.toString(node.getStartPositionLong()).equals(file.getFileName().toString())) {
                            throw new IOException("Transition node ID mismatch in " + file);
                        }
                        node.iterateConnections(connection -> {
                            final Catenary wire = convertTransition(node.getStartPosition(), connection);
                            final String id = wire.getHexId();
                            final Catenary reverse = pending.remove(id);
                            if (converted.containsKey(id)) {
                                throw new IllegalArgumentException("Duplicate transition wire " + id);
                            } else if (reverse == null) {
                                pending.put(id, wire);
                            } else if (matchesTransition(wire, reverse, true)) {
                                converted.put(id, wire);
                            } else {
                                throw new IllegalArgumentException("Conflicting reverse transition wire " + id);
                            }
                        });
                    }
                }
            }
            if (!pending.isEmpty()) throw new IOException("Unpaired transition wires: " + pending.size());
            if (converted.isEmpty()) return;

            // A matching ID only identifies the node pair, not the wire type or offsets.
            final Map<String, Catenary> missing = new HashMap<>(converted);
            for (Catenary existing : catenaries) {
                final Catenary expected = converted.get(existing.getHexId());
                if (expected != null) {
                    verifyTransition(expected, existing);
                    missing.remove(existing.getHexId());
                }
            }
            catenaries.addAll(missing.values());
            loader.save(false);
            for (Map.Entry<String, Catenary> entry : converted.entrySet()) {
                final String id = entry.getKey();
                final Path target = savePath.resolve(KEY_CATENARIES).resolve(id.substring(id.length() - 2)).resolve(id);
                try (java.io.InputStream input = Files.newInputStream(target);
                     org.mtr.libraries.org.msgpack.core.MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(input)) {
                    verifyTransition(entry.getValue(), new Catenary(new MessagePackReader(unpacker)));
                }
            }
            final Path backup = savePath.resolve(KEY_TRANS_CATENARIES + ".backup-" + UUID.randomUUID());
            Files.move(source, backup);
            MSDMain.MSD_CORE_LOG.info("Migrated {} transition wires, originals retained in {}", converted.size(), backup);
        } catch (Exception e) {
            MSDMain.MSD_CORE_LOG.error("Could not migrate transition wires, retaining {}", source, e);
        }
    }

    private static Catenary convertTransition(Position start, TransCatenaryNodeConnection connection) {
        final Position end = connection.getEndPoint();
        final CatenaryType type = switch (connection.getCatenaryType()) {
            case TRANS_CATENARY -> CatenaryType.CATENARY;
            case TRANS_ELECTRIC -> CatenaryType.ELECTRIC;
            default -> throw new IllegalArgumentException("Unknown transition wire type");
        };
        final OffsetPosition first = new OffsetPosition(connection.getTransXStart() - start.getX(), connection.getTransYStart() - start.getY(), connection.getTransZStart() - start.getZ());
        final OffsetPosition last = new OffsetPosition(connection.getTransXEnd() - end.getX(), connection.getTransYEnd() - end.getY(), connection.getTransZEnd() - end.getZ());
        final Catenary wire = new Catenary(start, end, first, last, type);
        if (start.equals(end) || !wire.isValid()) throw new IllegalArgumentException("Invalid transition wire " + wire.getHexId());
        return wire;
    }

    private static void verifyTransition(Catenary expected, Catenary actual) throws IOException {
        if (!actual.isValid() || !(matchesTransition(expected, actual, false) || matchesTransition(expected, actual, true))) {
            throw new IOException("Transition wire content mismatch " + expected.getHexId());
        }
    }

    private static boolean matchesTransition(Catenary a, Catenary b, boolean reverse) {
        return a.getCatenaryType() == b.getCatenaryType()
                && a.getPosition1().equals(reverse ? b.getPosition2() : b.getPosition1())
                && a.getPosition2().equals(reverse ? b.getPosition1() : b.getPosition2())
                && sameOffset(a.getOffsetPositionStart(), reverse ? b.getOffsetPositionEnd() : b.getOffsetPositionStart())
                && sameOffset(a.getOffsetPositionEnd(), reverse ? b.getOffsetPositionStart() : b.getOffsetPositionEnd());
    }

    private static boolean sameOffset(OffsetPosition a, OffsetPosition b) {
        return a.getX() == b.getX() && a.getY() == b.getY() && a.getZ() == b.getZ();
    }

    public static void loadCatenary(Path savePath, ObjectArraySet<Catenary> catenaries) {
        final ObjectArraySet<LegacyCatenaryNode> legacyCatenaryNodes = new ObjectArraySet<>();
        new FileLoader<>(legacyCatenaryNodes, LegacyCatenaryNode::new, savePath, KEY_CATENARIES);

        final Object2ObjectOpenHashMap<UUID, CatenaryNodeConnection.CatenaryType> catenaryCache = new Object2ObjectOpenHashMap<>();
        legacyCatenaryNodes.forEach(legacyCatenaryNode -> {
            final Position startPosition = legacyCatenaryNode.getStartPosition();
            final long startPositionLong = legacyCatenaryNode.getStartPositionLong();
            legacyCatenaryNode.iterateConnections(catenaryNodeConnection -> {
                final CatenaryNodeConnection.CatenaryType catenaryType = catenaryNodeConnection.getCatenaryType();
                final Position endPosition = catenaryNodeConnection.getEndPoint();
                final long endPositionLong = catenaryNodeConnection.getEndPointLong();
                final UUID uuid = getUuid(startPositionLong, endPositionLong);
                final CatenaryNodeConnection.CatenaryType oldCatenaryType = catenaryCache.get(uuid);
                if (oldCatenaryType != null) {
                    final Catenary catenary;
                    switch (catenaryType) {
                        case CATENARY:
                            catenary = new Catenary(startPosition, endPosition, new OffsetPosition(0, 0, 0), new OffsetPosition(0, 0, 0), CatenaryType.CATENARY);
                            break;
                        case ELECTRIC:
                            catenary = new Catenary(startPosition, endPosition, new OffsetPosition(0, 0, 0), new OffsetPosition(0, 0, 0), CatenaryType.ELECTRIC);
                            break;
                        default:
                            catenary = new Catenary(startPosition, endPosition, new OffsetPosition(0, 0, 0), new OffsetPosition(0, 0, 0), CatenaryType.RIGID_SOFT_CATENARY);
                            break;
                    }
                    catenaries.add(catenary);
                } else {
                    catenaryCache.put(uuid, catenaryType);
                }
            });
        });
    }

    public static void loadRigidCatenary(Path savePath, ObjectArraySet<RigidCatenary> rigidCatenaries) {
        final ObjectArraySet<LegacyRigidCatenaryNode> legacyRigidCatenaryNodes = new ObjectArraySet<>();
        new FileLoader<>(legacyRigidCatenaryNodes, LegacyRigidCatenaryNode::new, savePath, KEY_RIGID_CATENARIES);

        final Object2ObjectOpenHashMap<UUID, RigidCatenaryNodeConnection> rigidCatenaryCache = new Object2ObjectOpenHashMap<>();
        legacyRigidCatenaryNodes.forEach(legacyRigidCatenaryNode -> {
            final Position startPosition = legacyRigidCatenaryNode.getStartPosition();
            final long startPositionLong = legacyRigidCatenaryNode.getStartPositionLong();
            legacyRigidCatenaryNode.iterateConnections(rigidCatenaryNodeConnection -> {
                final Position endPosition = rigidCatenaryNodeConnection.getEndPosition();
                final long endPositionLong = rigidCatenaryNodeConnection.getEndPositionLong();
                final Angle startAngle = rigidCatenaryNodeConnection.getStartAngle();
                final Angle endAngle = rigidCatenaryNodeConnection.getEndAngle();
                final UUID uuid = getUuid(startPositionLong, endPositionLong);
                final RigidCatenaryNodeConnection oldRigidCatenaryConnection = rigidCatenaryCache.get(uuid);
                if (oldRigidCatenaryConnection != null) {
                    final RigidCatenary rigidCatenary = new RigidCatenary(startPosition, startAngle, endPosition, endAngle, RigidCatenary.Shape.QUADRATIC, 0);
                    rigidCatenaries.add(rigidCatenary);
                } else {
                    rigidCatenaryCache.put(uuid, rigidCatenaryNodeConnection);
                }
            });
        });
    }

    private static UUID getUuid(long value1, long value2) {
        return value1 > value2 ? new UUID(value1, value2) : new UUID(value2, value1);
    }
}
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
import java.util.HashSet;
import java.util.Set;
import java.util.Objects;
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
        final ObjectArraySet<LegacyTransCatenaryNode> legacyTransCatenaryNodes = new ObjectArraySet<>();
        try (java.util.stream.Stream<Path> files = Files.walk(source, 2)) {
            for (Path file : (Iterable<Path>) files.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))::iterator) {
                try (java.io.InputStream input = Files.newInputStream(file);
                     org.mtr.libraries.org.msgpack.core.MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(input)) {
                    legacyTransCatenaryNodes.add(new LegacyTransCatenaryNode(new MessagePackReader(unpacker)));
                }
            }
        } catch (Exception e) {
            MSDMain.MSD_CORE_LOG.error("Could not read legacy transition wires, retaining {}", source, e);
            return;
        }
        if (legacyTransCatenaryNodes.isEmpty()) {
            return;
        }
        final Set<String> known = new HashSet<>();
        catenaries.forEach(wire -> known.add(wire.getHexId()));
        final Set<String> converted = new HashSet<>();

        final Object2ObjectOpenHashMap<UUID, TransCatenaryNodeConnection.CatenaryType> transCatenaryCache = new Object2ObjectOpenHashMap<>();
        legacyTransCatenaryNodes.forEach(legacyTransCatenaryNode -> {
            final Position startPosition = legacyTransCatenaryNode.getStartPosition();
            final long startPositionLong = legacyTransCatenaryNode.getStartPositionLong();
            legacyTransCatenaryNode.iterateConnections(transCatenaryNodeConnection -> {
                final TransCatenaryNodeConnection.CatenaryType catenaryType = transCatenaryNodeConnection.getCatenaryType();
                final Position endPosition = transCatenaryNodeConnection.getEndPoint();
                final long endPositionLong = transCatenaryNodeConnection.getEndPointLong();
                final UUID uuid = getUuid(startPositionLong, endPositionLong);
                final TransCatenaryNodeConnection.CatenaryType oldCatenaryType = transCatenaryCache.get(uuid);
                if (oldCatenaryType != null) {
                    final Catenary catenary;
                    final OffsetPosition startOffsetPosition = new OffsetPosition(transCatenaryNodeConnection.getTransXStart() - startPosition.getX(), transCatenaryNodeConnection.getTransYStart() - startPosition.getY(), transCatenaryNodeConnection.getTransZStart() - startPosition.getZ());
                    final OffsetPosition endOffsetPosition = new OffsetPosition(transCatenaryNodeConnection.getTransXEnd() - endPosition.getX(), transCatenaryNodeConnection.getTransYEnd() - endPosition.getY(), transCatenaryNodeConnection.getTransZEnd() - endPosition.getZ());
                    if (Objects.requireNonNull(catenaryType) == TransCatenaryNodeConnection.CatenaryType.TRANS_CATENARY) {
                        catenary = new Catenary(startPosition, endPosition, startOffsetPosition, endOffsetPosition, CatenaryType.CATENARY);
                    } else {
                        catenary = new Catenary(startPosition, endPosition, startOffsetPosition, endOffsetPosition, CatenaryType.ELECTRIC);
                    }
                    if (catenary.isValid()) {
                        converted.add(catenary.getHexId());
                        if (known.add(catenary.getHexId())) {
                            catenaries.add(catenary);
                        }
                    }
                } else {
                    transCatenaryCache.put(uuid, catenaryType);
                }
            });
        });
        if (converted.isEmpty()) {
            MSDMain.MSD_CORE_LOG.warn("No complete transition wire pairs, retaining {}", source);
            return;
        }
        loader.save(false);
        try {
            for (String id : converted) {
                final Path target = savePath.resolve(KEY_CATENARIES).resolve(id.substring(id.length() - 2)).resolve(id);
                try (java.io.InputStream input = Files.newInputStream(target);
                     org.mtr.libraries.org.msgpack.core.MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(input)) {
                    final Catenary saved = new Catenary(new MessagePackReader(unpacker));
                    if (!saved.isValid() || !id.equals(saved.getHexId())) {
                        throw new IOException("Invalid saved transition wire " + id);
                    }
                }
            }
            final Path backup = savePath.resolve(KEY_TRANS_CATENARIES + ".backup-" + UUID.randomUUID());
            Files.move(source, backup);
            MSDMain.MSD_CORE_LOG.info("Migrated {} transition wires, originals retained in {}", converted.size(), backup);
        } catch (Exception e) {
            MSDMain.MSD_CORE_LOG.error("Could not verify or archive transition wires, retaining {}", source, e);
        }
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
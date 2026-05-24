package com.varun.demo.model;

import jakarta.persistence.*;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

@Entity
@Table(name = "knowledge_chunk")
public class KnowledgeChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title")
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Lob
    @Column(name = "embedding", columnDefinition = "LONGBLOB")
    @Convert(converter = FloatArrayBinaryConverter.class)
    private float[] embedding;

    public KnowledgeChunk() {}

    public KnowledgeChunk(String title, String content, float[] embedding) {
        this.title = title;
        this.content = content;
        this.embedding = embedding;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }

    @Converter
    public static class FloatArrayBinaryConverter implements AttributeConverter<float[], byte[]> {

        @Override
        public byte[] convertToDatabaseColumn(float[] attribute) {
            if (attribute == null) {
                return null;
            }
            ByteBuffer byteBuffer = ByteBuffer.allocate(attribute.length * 4);
            for (float val : attribute) {
                byteBuffer.putFloat(val);
            }
            return byteBuffer.array();
        }

        @Override
        public float[] convertToEntityAttribute(byte[] dbData) {
            if (dbData == null) {
                return null;
            }
            ByteBuffer byteBuffer = ByteBuffer.wrap(dbData);
            FloatBuffer floatBuffer = byteBuffer.asFloatBuffer();
            float[] floatArray = new float[floatBuffer.limit()];
            floatBuffer.get(floatArray);
            return floatArray;
        }
    }
}

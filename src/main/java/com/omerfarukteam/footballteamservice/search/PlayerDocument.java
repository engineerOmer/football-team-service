package com.omerfarukteam.footballteamservice.search;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

@Document(indexName = "players", createIndex = false)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PlayerDocument {

    @Id
    private Long id;

    @Field(type = FieldType.Text)
    private String firstName;

    @Field(type = FieldType.Text)
    private String lastName;

    @Field(type = FieldType.Keyword)
    private String nationality;

    @Field(type = FieldType.Keyword)
    private String position;

    @Field(type = FieldType.Integer)
    private Integer shirtNumber;

    @Field(type = FieldType.Long)
    private Long teamId;

    @Field(type = FieldType.Boolean)
    private boolean foreign;

    @Field(type = FieldType.Long)
    private long appearances;

    @Field(type = FieldType.Long)
    private long goals;

    @Field(type = FieldType.Long)
    private long assists;
}

/*
 * Compliance Reports
 * Copyright (C) 2022-2026 SonarSource Sàrl
 * mailto:info AT sonarsource DOT com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
package org.sonarsource.compliancereports.reports;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.sonarsource.compliancereports.reports.metadata.ComplianceStandardMetadata;
import org.sonarsource.compliancereports.reports.metadata.MetadataType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MetadataLoaderTest {

  @Test
  void shouldLoadEmptyMetadataIfNoneExists() {
    var underTest = new MetadataLoader(Set.of());
    assertThat(underTest.getAllMetadata()).isEmpty();
  }

  @Nested
  class WhenGettingMetadataAsString {
    @Test
    void shouldThrowUnableToGetFileContents() {
      MetadataType faultyMetadataType = () -> "NonExistentFile.yml";
      Set<MetadataType> metadataTypes = Set.of(faultyMetadataType);
      assertThatThrownBy(() -> new MetadataLoader(metadataTypes))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("Unable to load metadata: NonExistentFile.yml");
    }

    @Test
    void shouldLoadMetadata() {
      MetadataType metadataType = () -> "TestMetadata.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      Map<ReportKey, CategoryTree> metadata = metaDataLoader.getAllMetadata();

      assertThat(metadata)
        .hasEntrySatisfying(new ReportKey("test", "V1"), buckets -> {
          assertThat(buckets.getChildren()).hasSize(3);
        });
    }

    @Test
    void shouldReturnStandardNames() {
      MetadataType metadataType = () -> "TestMetadata.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      Set<String> standardNames = metaDataLoader.getAllReportsAsStrings();

      assertThat(standardNames).containsOnly("test:V1", "test:V2");
    }

    @Test
    void getAllMetadata_shouldReturnUnmodifiableMap() {
      MetadataType metadataType = () -> "TestMetadata.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      Map<ReportKey, CategoryTree> metadata = metaDataLoader.getAllMetadata();
      ReportKey newKey = new ReportKey("evil", "V1");
      ReportKey existingKey = new ReportKey("test", "V1");

      assertThatThrownBy(() -> metadata.put(newKey, null))
        .isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(() -> metadata.remove(existingKey))
        .isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(metadata::clear)
        .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void getAllMetadata_treeChildren_shouldBeUnmodifiable() {
      MetadataType metadataType = () -> "TestMetadata.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      CategoryTree tree = metaDataLoader.getAllMetadata().get(new ReportKey("test", "V1"));
      Set<CategoryTree.CategoryTreeNode> children = tree.getChildren();

      assertThatThrownBy(children::clear)
        .isInstanceOf(UnsupportedOperationException.class);
    }
  }

  @Nested
  class WhenGettingSanitizedMetadata {
    @Test
    void shouldLoadEmptyMetadataIfNoneExists() {
      var underTest = new MetadataLoader(Set.of());
      assertThat(underTest.getSanitizedMetadata()).isEmpty();
    }

    @Test
    void shouldLoadMetadata() {
      MetadataType metadataType = () -> "MetadataWithInclusiveLevels.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      Map<String, ComplianceStandardMetadata.Report> metadata = metaDataLoader.getSanitizedMetadata();

      assertThat(metadata)
        .hasEntrySatisfying("levels-test", report -> {
          assertThat(report.versions()).hasSize(1);
          List<ComplianceStandardMetadata.Report.Category> categories = report.versions().get(0).categories();
          assertThat(categories).hasSize(1);
          assertThat(flatten(categories, new ArrayList<>()).stream()
            .flatMap(c -> c.rules() == null ? Stream.of() : c.rules().stream())
            .toList()).isEmpty();
        });
    }

    @Test
    void shouldReturnDeeplyUnmodifiableSanitizedMetadata() {
      MetadataType metadataType = () -> "MetadataWithInclusiveLevels.yml";
      MetadataLoader metaDataLoader = new MetadataLoader(Set.of(metadataType));
      Map<String, ComplianceStandardMetadata.Report> metadata = metaDataLoader.getSanitizedMetadata();
      ComplianceStandardMetadata.Report report = metadata.get("levels-test");

      List<ComplianceStandardMetadata.Report.Levels.LevelValue> levelValues = report.levels().values();
      List<ComplianceStandardMetadata.Report.Version> versions = report.versions();
      List<ComplianceStandardMetadata.Report.Category> categories = versions.get(0).categories();

      assertThat(levelValues).hasSize(3);
      assertThatThrownBy(levelValues::clear).isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(versions::clear).isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(categories::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void withoutRules_shouldDefensivelyCopyNestedCollections() {
      var reportUrl = new ComplianceStandardMetadata.Report.ReportUrl("name", "https://example.com");
      List<ComplianceStandardMetadata.Report.ReportUrl> urls = new ArrayList<>(List.of(reportUrl));
      Set<String> cwes = new HashSet<>(Set.of("CWE-1"));
      List<ComplianceStandardMetadata.Report.Levels.LevelValue> levelValues = new ArrayList<>(
        List.of(new ComplianceStandardMetadata.Report.Levels.LevelValue("low", "")));
      var category = new ComplianceStandardMetadata.Report.Category("cat", null, null, null, urls, Set.of("java:S1"), null, null, cwes);
      var version = new ComplianceStandardMetadata.Report.Version("V1", "V1", null, urls, new ArrayList<>(List.of(category)));
      var report = new ComplianceStandardMetadata.Report("name", "key", null, null, urls,
        new ComplianceStandardMetadata.Report.Taxonomy("cat", null, null),
        new ComplianceStandardMetadata.Report.Levels("levels", "", true, levelValues),
        new ArrayList<>(List.of(version)));

      ComplianceStandardMetadata.Report sanitized = report.withoutRules();
      ComplianceStandardMetadata.Report.Version sanitizedVersion = sanitized.versions().get(0);
      ComplianceStandardMetadata.Report.Category sanitizedCategory = sanitizedVersion.categories().get(0);

      // mutate the original collections
      urls.clear();
      cwes.add("CWE-2");
      levelValues.clear();

      assertThat(sanitized.urls()).containsExactly(reportUrl);
      assertThat(sanitized.levels().values()).hasSize(1);
      assertThat(sanitizedVersion.urls()).containsExactly(reportUrl);
      assertThat(sanitizedCategory.urls()).containsExactly(reportUrl);
      assertThat(sanitizedCategory.cwes()).containsExactly("CWE-1");
      assertThat(sanitizedCategory.rules()).isNull();

      List<ComplianceStandardMetadata.Report.ReportUrl> sanitizedUrls = sanitized.urls();
      Set<String> sanitizedCwes = sanitizedCategory.cwes();
      assertThatThrownBy(sanitizedUrls::clear).isInstanceOf(UnsupportedOperationException.class);
      assertThatThrownBy(() -> sanitizedCwes.add("CWE-3")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void withoutRules_shouldKeepNullCollectionsNull() {
      var category = new ComplianceStandardMetadata.Report.Category("cat", null, null, null, null, null, null, null, null);
      var version = new ComplianceStandardMetadata.Report.Version("V1", "V1", null, null, List.of(category));
      var report = new ComplianceStandardMetadata.Report("name", "key", null, null, null,
        new ComplianceStandardMetadata.Report.Taxonomy("cat", null, null), null, List.of(version));

      ComplianceStandardMetadata.Report sanitized = report.withoutRules();
      ComplianceStandardMetadata.Report.Version sanitizedVersion = sanitized.versions().get(0);
      ComplianceStandardMetadata.Report.Category sanitizedCategory = sanitizedVersion.categories().get(0);

      assertThat(sanitized.urls()).isNull();
      assertThat(sanitized.levels()).isNull();
      assertThat(sanitizedVersion.urls()).isNull();
      assertThat(sanitizedCategory.urls()).isNull();
      assertThat(sanitizedCategory.cwes()).isNull();
    }

    private static List<ComplianceStandardMetadata.Report.Category> flatten(List<ComplianceStandardMetadata.Report.Category> nodes,
      List<ComplianceStandardMetadata.Report.Category> accumulator) {
      for (var node : nodes) {
        accumulator.add(node);
        if (node.subcategories() != null) {
          flatten(node.subcategories(), accumulator);
        }
      }
      return accumulator;
    }
  }
}

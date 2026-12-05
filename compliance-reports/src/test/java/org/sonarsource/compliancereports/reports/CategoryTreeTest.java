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

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.sonarsource.compliancereports.reports.metadata.ComplianceStandardMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CategoryTreeTest {

  @Test
  void givenMetadataWithNestedCategories_shouldParseTree() {
    ComplianceStandardMetadata.Report.Version given = new ComplianceStandardMetadata.Report.Version(
      "version",
      "",
      null,
      null,
      List.of(
        new ComplianceStandardMetadata.Report.Category("cat1", null, null, null, null, Set.of("a", "b", "c"), List.of(
          new ComplianceStandardMetadata.Report.Category("cat1.1", null, null, null, null, Set.of("d", "e", "f"), List.of(
            new ComplianceStandardMetadata.Report.Category("cat1.1.1", null, null, null, null, Set.of("g", "h", "i"), null, null, null),
            new ComplianceStandardMetadata.Report.Category("cat1.1.2", null, null, null, null, Set.of("j", "k", "l"), null, null, null)
          ), null, null)), null, null),
        new ComplianceStandardMetadata.Report.Category("cat2", null, null, null, null, Set.of("a", "b", "c"), List.of(
          new ComplianceStandardMetadata.Report.Category("cat2.1", null, null, null, null, Set.of("d", "e", "f"), List.of(
            new ComplianceStandardMetadata.Report.Category("cat2.1.1", null, null, null, null, Set.of("g", "h", "i"), null, null, null)), null, null),
          new ComplianceStandardMetadata.Report.Category("cat2.2", null, null, null, null, Set.of("d", "e", "f"), List.of(
            new ComplianceStandardMetadata.Report.Category("cat2.2.1", null, null, null, null, Set.of("g", "h", "i"), null, null, null)
          ), null, null)), null, null)
      )
    );

    CategoryTree underTest = new CategoryTree("key", given, null);

    assertThat(underTest.getChildren()).hasSize(2);
    assertThat(countAllNodes(underTest.getChildren())).isEqualTo(9);
  }

  @Test
  void getChildren_shouldReturnUnmodifiableSet() {
    ComplianceStandardMetadata.Report.Version given = new ComplianceStandardMetadata.Report.Version(
      "version", "", null, null,
      List.of(new ComplianceStandardMetadata.Report.Category("cat1", null, null, null, null, Set.of("a"), null, null, null)));

    CategoryTree underTest = new CategoryTree("key", given, null);
    Set<CategoryTree.CategoryTreeNode> children = underTest.getChildren();

    assertThatThrownBy(() -> children.add(null)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(children::clear).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void generatedTreeNodes_shouldHaveUnmodifiableChildrenAndRuleKeys() {
    ComplianceStandardMetadata.Report.Version given = new ComplianceStandardMetadata.Report.Version(
      "version", "", null, null,
      List.of(new ComplianceStandardMetadata.Report.Category("cat1", null, null, null, null, Set.of("a", "b"), List.of(
        new ComplianceStandardMetadata.Report.Category("cat1.1", null, null, null, null, Set.of("c"), null, null, null)
      ), null, null)));

    CategoryTree underTest = new CategoryTree("key", given, null);
    CategoryTree.CategoryTreeNode cat1 = underTest.getChildren().iterator().next();
    Set<String> cat1RuleKeys = cat1.ruleKeys();
    Set<CategoryTree.CategoryTreeNode> cat1Children = cat1.children();

    assertThatThrownBy(() -> cat1RuleKeys.add("z")).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(cat1Children::clear).isInstanceOf(UnsupportedOperationException.class);

    Set<String> cat11RuleKeys = cat1Children.iterator().next().ruleKeys();
    assertThatThrownBy(() -> cat11RuleKeys.add("z")).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void categoryTreeNode_shouldCopyRuleKeysAndChildrenSoExternalMutationHasNoEffect() {
    Set<String> ruleKeys = new HashSet<>(Set.of("a", "b"));
    Set<CategoryTree.CategoryTreeNode> children = new HashSet<>();

    CategoryTree.CategoryTreeNode node = new CategoryTree.CategoryTreeNode("cat1", ruleKeys, children, null, false, 0, null, null);

    // mutate the original mutable collections passed into the constructor
    ruleKeys.add("c");
    children.add(new CategoryTree.CategoryTreeNode("intruder", Set.of(), Set.of(), null, false, 0, null, null));

    assertThat(node.ruleKeys()).containsExactlyInAnyOrder("a", "b");
    assertThat(node.children()).isEmpty();
  }

  @Test
  void categoryTreeNode_withNonNullCwes_shouldBeUnmodifiable() {
    CategoryTree.CategoryTreeNode node = new CategoryTree.CategoryTreeNode("cat1", Set.of(), Set.of(), null, false, 0, null, Set.of("CWE-1"));
    Set<String> cwes = node.cwes();

    assertThatThrownBy(() -> cwes.add("CWE-2")).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void categoryTreeNode_withNullCwes_shouldRemainNull() {
    CategoryTree.CategoryTreeNode node = new CategoryTree.CategoryTreeNode("cat1", Set.of(), Set.of(), null, false, 0, null, null);

    assertThat(node.cwes()).isNull();
  }

  @Test
  void categoryTreeNode_withNullRuleKeysAndChildren_shouldDefaultToEmptySets() {
    CategoryTree.CategoryTreeNode node = new CategoryTree.CategoryTreeNode("cat1", null, null, null, false, 0, null, null);
    Set<String> ruleKeys = node.ruleKeys();
    Set<CategoryTree.CategoryTreeNode> children = node.children();

    assertThat(ruleKeys).isEmpty();
    assertThat(children).isEmpty();
    assertThatThrownBy(() -> ruleKeys.add("x")).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> children.add(node)).isInstanceOf(UnsupportedOperationException.class);
  }

  private static int countAllNodes(Set<CategoryTree.CategoryTreeNode> nodes) {
    return nodes.stream().mapToInt(CategoryTreeTest::countNodes).sum();
  }

  private static int countNodes(CategoryTree.CategoryTreeNode node) {
    return 1 + countAllNodes(node.children());
  }
}

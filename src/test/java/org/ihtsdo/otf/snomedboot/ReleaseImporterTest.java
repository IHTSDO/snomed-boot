package org.ihtsdo.otf.snomedboot;

import com.google.common.collect.Sets;
import org.ihtsdo.otf.snomedboot.domain.ConceptConstants;
import org.ihtsdo.otf.snomedboot.factory.LoadingProfile;
import org.ihtsdo.otf.snomedboot.factory.TestComponentFactory;
import org.junit.Test;
import org.snomed.otf.snomedboot.testutil.ZipUtil;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class ReleaseImporterTest {

	@Test
	public void testLoadEffectiveComponentsSnapshot() throws ReleaseImportException, IOException {
		File baseRF2SnapshotZip = ZipUtil.zipDirectoryRemovingCommentsAndBlankLines("src/test/resources/SnomedCT_MiniRF2_Base_snapshot");
		File extensionRF2SnapshotZip = ZipUtil.zipDirectoryRemovingCommentsAndBlankLines("src/test/resources/SnomedCT_MiniRF2_Extension_snapshot");

		ReleaseImporter releaseImporter = new ReleaseImporter();


		// Load base release
		TestComponentFactory testComponentFactory = new TestComponentFactory();
		LoadingProfile complete = LoadingProfile.complete;
		complete.getIncludedReferenceSetFilenamePatterns().add(".*OWL.*");
		releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(baseRF2SnapshotZip), complete, testComponentFactory, true);

		List<String> conceptLines = testComponentFactory.getConceptLines();
		assertEquals(11, conceptLines.size());

		assertTrue("Concept 362969004 is active in the base release", conceptLines.contains("362969004|20170131|1|900000000000207008"));
		assertTrue("Concept 73211009 is in the international module in the base release", conceptLines.contains("73211009|20170731|1|900000000000207008"));
		assertTrue("Refset Member c69ad177-9756-4ad1-a8b3-02407ca95b36 is active in the base release", testComponentFactory.getRefsetMemberLines().contains("c69ad177-9756-4ad1-a8b3-02407ca95b36|20170131|1|900000000000012004"));
		assertTrue("Text Definition 1228465017 is active", testComponentFactory.getDescriptionLines().contains("1228465017|20170731|1|900000000000207008"));


		// Load extension release
		testComponentFactory = new TestComponentFactory();
		releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(extensionRF2SnapshotZip), LoadingProfile.complete, testComponentFactory, true);

		conceptLines = testComponentFactory.getConceptLines();
		assertEquals(4, conceptLines.size());

		assertTrue("Concept 362969004 is inactive in the extension release", conceptLines.contains("362969004|20170231|0|100101001"));
		assertTrue("Concept 73211009 is in the extension module in the base release", conceptLines.contains("73211009|20160231|1|100101001"));
		assertTrue("Refset Member c69ad177-9756-4ad1-a8b3-02407ca95b36 is inactive in the base release", testComponentFactory.getRefsetMemberLines().contains("c69ad177-9756-4ad1-a8b3-02407ca95b36|20170231|0|100101001"));


		// Load just the model module
		testComponentFactory = new TestComponentFactory();
		LoadingProfile loadingProfileWithModuleId = LoadingProfile.complete.withModuleIds(ConceptConstants.MODEL_MODULE);
		releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(baseRF2SnapshotZip), loadingProfileWithModuleId, testComponentFactory, true);

		conceptLines = testComponentFactory.getConceptLines();
		assertEquals(6, conceptLines.size());


		// Filter by model effective-time
		testComponentFactory = new TestComponentFactory();
		Map<String, Integer> moduleEffectiveTimesAlreadyImported = Map.of(
				"900000000000207008", 20170131,
				"900000000000012004", 20170131
				);
		LoadingProfile loadingProfileWithModuleEffectiveTimeFilter = LoadingProfile.complete.withModuleEffectiveTimeFilter(moduleEffectiveTimesAlreadyImported);
		releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(baseRF2SnapshotZip), loadingProfileWithModuleEffectiveTimeFilter, testComponentFactory, true);

		conceptLines = testComponentFactory.getConceptLines();
		assertEquals(1, conceptLines.size());


		// Load effective components
		testComponentFactory = new TestComponentFactory();
		releaseImporter.loadEffectiveSnapshotReleaseFileStreams(Sets.newHashSet(new FileInputStream(baseRF2SnapshotZip), new FileInputStream(extensionRF2SnapshotZip)), LoadingProfile.complete, testComponentFactory, true);

		conceptLines = testComponentFactory.getConceptLines();
		assertEquals(12, conceptLines.size());

		// Example of concept state overridden in extension
		assertTrue("Concept 362969004 is inactive in the effective release", conceptLines.contains("362969004|20170231|0|100101001"));
        assertFalse("The state of 362969004 from the base release has not been loaded", conceptLines.contains("362969004|20170131|1|900000000000207008"));

		// Example of donated content without extension inactivation
		assertTrue("Concept 73211009 is in the international module in the effective release", conceptLines.contains("73211009|20170731|1|900000000000207008"));
        assertFalse("The state of 73211009 from the extension release has not been loaded", conceptLines.contains("73211009|20160231|1|100101001"));

		assertTrue("Refset Member c69ad177-9756-4ad1-a8b3-02407ca95b36 is inactive in the effective release", testComponentFactory.getRefsetMemberLines().contains("c69ad177-9756-4ad1-a8b3-02407ca95b36|20170231|0|100101001"));

		// Similar assertions for other component types
		assertTrue("Description 2638112015 is inactive in the effective release", testComponentFactory.getDescriptionLines().contains("2638112015|20170231|0|100101001"));
		assertTrue("Description 754737012 is inactive in the effective release", testComponentFactory.getDescriptionLines().contains("754737012|20170231|0|100101001"));
		assertTrue("Relationship 200007001 is inactive in the effective release", testComponentFactory.getRelationshipLines().contains("200007001|20170231|0|100101001"));
		assertTrue("Concrete Relationship 222010001 is active in the effective release", testComponentFactory.getConcreteRelationshipLines().contains("222010001|20210131|1|900000000000207008"));
		assertTrue("Stated Relationship 100007001 is inactive in the effective release", testComponentFactory.getRelationshipLines().contains("100007001|20170231|0|100101001"));
		assertTrue("Alternative Identifier 634-6 is active in the effective release", testComponentFactory.getIdentifierLines().contains("634-6|20180131|1|715515008|705114005|22071010000106"));

		// Load effective components, exclude inactive
		testComponentFactory = new TestComponentFactory();
		// Exclude loading inactive concepts
		LoadingProfile loadingProfile = LoadingProfile.complete.withoutInactiveConcepts();
		releaseImporter.loadEffectiveSnapshotReleaseFileStreams(Sets.newHashSet(new FileInputStream(baseRF2SnapshotZip), new FileInputStream(extensionRF2SnapshotZip)), loadingProfile, testComponentFactory, true);

		conceptLines = testComponentFactory.getConceptLines();
		assertEquals("Only 10 concepts should be loaded. The later inactive concept row is used to block loading the earlier dated active row.",
				10, conceptLines.size());
	}

	@Test
	public void testLoadFull() throws IOException, ReleaseImportException {
		File baseRF2FullZip = ZipUtil.zipDirectoryRemovingCommentsAndBlankLines("src/test/resources/SnomedCT_MiniRF2_Base_full");

		ReleaseImporter releaseImporter = new ReleaseImporter();
		TestComponentFactory testComponentFactory = new TestComponentFactory();

		releaseImporter.loadFullReleaseFiles(new FileInputStream(baseRF2FullZip), LoadingProfile.complete, testComponentFactory, true);

		assertEquals(5, testComponentFactory.getVersionsLoaded().size());
		assertEquals("[20020131, 20030731, 20170131, 20180131, 20180731]", testComponentFactory.getVersionsLoaded().toString());

		assertEquals(11, testComponentFactory.getConceptLines().size());
		assertEquals(1, testComponentFactory.getIdentifierLines().size());
	}

	@Test
	public void testCollectReleaseFile() {
		ReleaseFiles releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Concept_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_Concept_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Concept_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_Concept_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Concept_XExtension_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(0, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Concept_SnapshotXExtension_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(0, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_ConceptXExtension_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(0, releaseFiles.getConceptPaths().size());


		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Description_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Description_Snapshot-en_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_Description_Snapshot-EN_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Description_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_Description_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());


		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Relationship_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Relationship_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_Relationship_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRelationshipPaths().size());


		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_RelationshipConcreteValues_Snapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConcreteRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_RelationshipConcreteValues_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConcreteRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_RelationshipConcreteValues_XExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getConcreteRelationshipPaths().size());


		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_Refset_SimpleSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_cissccRefset_MRCMAttributeDomainSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xder2_cissccRefset_MRCMAttributeDomainSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xder2_cissccRefset_MRCMAttributeDomainXExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_cRefset_LanguageSpanishExtensionSnapshot-es_INT_20180430.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xder2_cisscczRefset_MRCMAttributeDomainXExtensionSnapshot_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals("Should not match because of z in additional columns type list.", 0, releaseFiles.getRefsetPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xder2_cissccRefset_MRCMAttributeDomainSnapshotXExtension_INT_20180731.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals("Should not match because no underscore after Snapshot.", 0, releaseFiles.getRefsetPaths().size());

	}

	@Test
	public void testCollectUKReleaseFile() {
		ReleaseFiles releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Description_Snapshot-en-GB_GB1000000_20181031.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_TextDefinition_Snapshot-en-GB_GB1000000_20181031.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(1, releaseFiles.getTextDefinitionPaths().size());
	}

	@Test
	public void testCollectReleaseFileWithPackageType() {
		ReleaseFiles releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_ConceptEdition_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("xsct2_ConceptExtension_Full_BE1000172_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_ConceptDerivative_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(3, releaseFiles.getConceptPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_DescriptionEdition_Full-en_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_DescriptionExtension_Snapshot-en-GB_GB1000000_20270701.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(2, releaseFiles.getDescriptionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_TextDefinitionEdition_Full-en_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(1, releaseFiles.getTextDefinitionPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_StatedRelationshipEdition_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(1, releaseFiles.getStatedRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_RelationshipEdition_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(1, releaseFiles.getRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_RelationshipConcreteValuesEdition_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(1, releaseFiles.getConcreteRelationshipPaths().size());

		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_IdentifierEdition_Delta_INT_20270701.txt").toPath(), "Delta", releaseFiles);
		assertEquals(1, releaseFiles.getIdentifierPaths().size());

		// Refset files also carry the tag directly after the content type
		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_RefsetEdition_SimpleFull_INT_20261001.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_RefsetExtension_163381000267102SimpleFull_KR1000267_20261215.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_cRefsetEdition_LanguageFull-en_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_sRefsetEdition_OWLExpressionFull_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_cissccRefsetDerivative_MRCMAttributeDomainFull_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(5, releaseFiles.getRefsetPaths().size());

		// Only a known package type, directly after the refset content type
		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_RefsetRelease_SimpleFull_INT_20261001.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("der2_Refset_Edition_SimpleFull_INT_20261001.txt").toPath(), "Full", releaseFiles);
		assertEquals(0, releaseFiles.getRefsetPaths().size());

		assertTrue(ReleaseImporter.ImportRun.isRefsetFile("der2_RefsetEdition_SimpleFull_INT_20261001.txt"));
		assertTrue(ReleaseImporter.ImportRun.isRefsetFile("der2_cRefset_LanguageSnapshot-en_INT_20250101.txt"));
		assertFalse(ReleaseImporter.ImportRun.isRefsetFile("sct2_ConceptEdition_Full_INT_20270701.txt"));

		// Only a known package type, directly after the content type
		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_ConceptRelease_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_Concept_Edition_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		ReleaseImporter.ImportRun.collectReleaseFile(new File("Edition_sct2_Concept_Full_INT_20270701.txt").toPath(), "Full", releaseFiles);
		assertEquals(0, releaseFiles.getConceptPaths().size());

		// Wrong release type
		releaseFiles = new ReleaseFiles();
		ReleaseImporter.ImportRun.collectReleaseFile(new File("sct2_ConceptEdition_Full_INT_20270701.txt").toPath(), "Snapshot", releaseFiles);
		assertEquals(0, releaseFiles.getConceptPaths().size());
	}

	@Test
	public void testLoadSnapshotWithPackageTypeInFileNames() throws ReleaseImportException, IOException {
		Path legacyNamed = Paths.get("src/test/resources/SnomedCT_MiniRF2_Base_snapshot");
		Path packageTypeNamed = Files.createTempDirectory("SnomedCT_MiniRF2_Base_snapshot_package_type");
		try (Stream<Path> files = Files.walk(legacyNamed)) {
			for (Path file : files.filter(Files::isRegularFile).toList()) {
				// e.g. sct2_Concept_Snapshot_INT_20210131.txt -> sct2_ConceptEdition_Snapshot_INT_20210131.txt
				// and sct2_sRefset_OWLAxiomSnapshot_INT_20210131.txt -> sct2_sRefsetEdition_OWLAxiomSnapshot_INT_20210131.txt
				String name = file.getFileName().toString();
				String renamed = name.replaceFirst("^(x?(sct|der)2_[^_]+)_", "$1Edition_");
				Path target = packageTypeNamed.resolve(legacyNamed.relativize(file)).resolveSibling(renamed);
				Files.createDirectories(target.getParent());
				Files.copy(file, target);
			}
		}

		TestComponentFactory legacyFactory = new TestComponentFactory();
		new ReleaseImporter().loadSnapshotReleaseFiles(new FileInputStream(ZipUtil.zipDirectoryRemovingCommentsAndBlankLines(legacyNamed.toString())),
				LoadingProfile.complete, legacyFactory, true);

		TestComponentFactory packageTypeFactory = new TestComponentFactory();
		new ReleaseImporter().loadSnapshotReleaseFiles(new FileInputStream(ZipUtil.zipDirectoryRemovingCommentsAndBlankLines(packageTypeNamed.toString())),
				LoadingProfile.complete, packageTypeFactory, true);

		assertEquals(11, packageTypeFactory.getConceptLines().size());
		assertEquals(legacyFactory.getConceptLines(), packageTypeFactory.getConceptLines());
		assertEquals(legacyFactory.getDescriptionLines().size(), packageTypeFactory.getDescriptionLines().size());
		assertEquals(legacyFactory.getRelationshipLines().size(), packageTypeFactory.getRelationshipLines().size());
		assertEquals(legacyFactory.getConcreteRelationshipLines().size(), packageTypeFactory.getConcreteRelationshipLines().size());
		assertEquals(legacyFactory.getRefsetMemberLines().size(), packageTypeFactory.getRefsetMemberLines().size());
		assertEquals(legacyFactory.getIdentifierLines().size(), packageTypeFactory.getIdentifierLines().size());
		assertFalse(packageTypeFactory.getRefsetMemberLines().isEmpty());
	}

	@Test
	public void testLoadInvalidConceptRF2() throws IOException {
		File baseRF2SnapshotZip = ZipUtil.zipDirectoryRemovingCommentsAndBlankLines("src/test/resources/SnomedCT_MiniRF2_Base_invalid_rf2");
		ReleaseImporter releaseImporter = new ReleaseImporter();

		TestComponentFactory testComponentFactory = new TestComponentFactory();
		LoadingProfile complete = LoadingProfile.complete;
		try {
			releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(baseRF2SnapshotZip), complete, testComponentFactory, true);
			fail("Should throw exception because of bad file content.");
		} catch (ReleaseImportException e) {
			assertEquals("Invalid RF2 content. Less than five tab separated columns found in first line of sct2_Concept_Snapshot_INT_20170131.txt.", e.getMessage());
		}
	}

	@Test
	public void testLoadInvalidRF2LoadedInThreads() throws IOException {
		File baseRF2SnapshotZip = ZipUtil.zipDirectoryRemovingCommentsAndBlankLines("src/test/resources/SnomedCT_MiniRF2_Base_invalid_description_rf2");
		ReleaseImporter releaseImporter = new ReleaseImporter();

		TestComponentFactory testComponentFactory = new TestComponentFactory();
		LoadingProfile complete = LoadingProfile.complete;
		try {
			releaseImporter.loadSnapshotReleaseFiles(new FileInputStream(baseRF2SnapshotZip), complete, testComponentFactory, true);
			fail("Should throw exception because of bad file content.");
		} catch (ReleaseImportException e) {
			assertEquals("Failed to load release files during release import process. 1 exceptions caught in threads. " +
					"First exception: Invalid RF2 content. 'id' not found as first value in tab separated first line of sct2_Description_Snapshot-en_INT_20170131.txt.", e.getMessage());
		}
	}
}

package it.lumina.app.ui

import it.lumina.domain.Guardian

/**
 * Original celestial engravings. The same catalogue coordinates feed the bright stars,
 * the soft curved trails and the straight sight lines between them. The sky's coordinate
 * system is 1000 × 700 with a downward Y axis. Shared vertices are always projected together.
 */
internal data class AstralPoint(val x: Int, val y: Int)

internal class AstralAtlas private constructor(
    val lines: List<List<AstralPoint>>,
    val jewels: Set<AstralPoint>,
    val description: String
) {
    companion object {
        fun create(guardian: Guardian, stage: Int): AstralAtlas {
            val atlas = Engraving(stage.coerceIn(1, 3))
            val description = when (guardian) {
                Guardian.FENN -> atlas.fox()
                Guardian.DRAKO -> atlas.dragon()
                Guardian.NYX -> atlas.owl()
                Guardian.MILO -> atlas.deer()
                Guardian.NAMI -> atlas.otter()
            }
            return AstralAtlas(atlas.lines, atlas.jewels, description)
        }
    }

    private class Engraving(val stage: Int) {
        val lines = mutableListOf<List<AstralPoint>>()
        val jewels = linkedSetOf<AstralPoint>()
        private fun coordinates(points: IntArray) =
            points.asList().chunked(2).map { AstralPoint(it.first(), it.last()) }

        private fun line(vararg points: Int) { lines += coordinates(points) }
        private fun mirror(vararg points: Int) {
            line(*points)
            lines += lines.last().map { it.copy(x = 1000 - it.x) }
        }
        private fun jewels(vararg points: Int) { jewels += coordinates(points) }

        fun fox(): String {
            // Profile, lifted snout, collar of fur and crescent-shaped chest.
            line(432,302, 420,244, 429,161, 467,193, 497,231, 536,223,
                559,187, 595,162, 595,231, 618,261, 643,282, 701,298,
                685,326, 623,346, 603,366, 627,383, 601,390, 568,464,
                526,511, 484,450, 427,415, 454,408, 393,377, 421,371, 400,320, 432,302)
            line(467,264, 452,201, 497,231)
            line(536,223, 595,231, 570,272, 605,291, 618,261)
            line(570,272, 580,294, 605,291, 623,314, 685,326)
            line(421,371, 483,325, 534,370, 603,366)
            line(484,450, 523,417, 568,464)
            jewels(580,294, 701,298, 523,417)
            if (stage == 1) {
                // Seated cub with tail resting over its paws.
                line(427,415, 371,472, 353,524, 396,552, 547,552,
                    566,585, 492,603, 317,600, 248,547, 205,475, 209,395,
                    261,321, 295,252, 320,325, 306,411, 340,483, 353,524)
                line(209,395, 254,416, 306,411)
                line(601,390, 612,484, 608,552, 639,579, 620,599, 566,585)
                line(526,511, 547,552)
                jewels(295,252)
                return "Volpe accovacciata, la coda raccolta sulle zampe"
            }
            line(427,415, 361,506, 333,583, 383,552, 369,617, 484,543,
                526,511, 570,539, 654,616, 626,547, 672,576, 603,448, 601,390)
            line(484,543, 526,605, 570,539)
            jewels(526,605)
            if (stage == 2) {
                line(361,506, 256,457, 184,368, 165,266, 128,183, 233,214,
                    313,305, 351,421, 393,377)
                line(333,583, 204,554, 111,470, 76,370, 157,415, 256,457)
                line(672,576, 789,497, 835,421, 827,346, 887,233, 776,278,
                    750,373, 685,415, 603,448)
                jewels(128,183, 76,370, 887,233)
                return "Volpe dal manto stellato con tre code di fiamma"
            }
            // Nine distinct, layered tips arching above the final form.
            line(454,180, 465,130, 513,44, 535,135, 536,223)
            line(432,302, 370,234, 335,81, 402,128, 429,161)
            line(595,231, 635,146, 704,83, 697,149, 660,234, 643,282)
            line(393,377, 308,297, 235,194, 164,153, 212,276, 296,368, 361,506)
            line(701,298, 774,178, 865,142, 824,249, 724,357, 601,390)
            line(361,506, 250,447, 161,397, 79,292, 192,313, 296,368)
            line(603,448, 742,393, 837,324, 948,308, 852,397, 719,484, 654,516)
            line(333,583, 195,578, 100,510, 222,517, 304,500, 361,506)
            line(672,576, 795,566, 909,476, 787,506, 719,484)
            jewels(513,44, 335,81, 704,83, 164,153, 865,142, 79,292,
                948,308, 100,510, 909,476)
            return "Volpe celeste con nove code disposte a corona"
        }

        fun dragon(): String {
            // A long jaw and swept crystal horns. Curled tail frames the lower sky.
            line(607,367, 628,303, 606,242, 537,199, 633,212,
                586,142, 690,196, 727,202, 772,252, 852,273, 858,308,
                811,334, 730,326, 704,351, 736,417, 720,476, 646,531,
                501,529, 439,574, 327,601, 203,566, 119,484, 220,511,
                349,488, 407,441, 486,396, 556,414, 607,367)
            line(633,212, 684,250, 727,202)
            line(684,250, 727,269, 759,252, 772,252)
            line(727,269, 703,304, 755,304, 811,307, 858,308)
            line(730,326, 673,312, 665,379, 701,419, 720,476)
            line(556,414, 543,469, 501,529)
            line(646,531, 660,474, 599,445, 574,486, 610,558, 593,608, 641,595)
            line(407,441, 468,466, 434,512, 460,538, 439,574)
            jewels(727,269, 852,273, 586,142, 119,484)
            if (stage == 1) {
                line(486,396, 429,287, 351,247, 257,270, 188,331, 270,337,
                    215,410, 335,395, 349,488)
                line(429,287, 270,337)
                line(429,287, 335,395)
                return "Drago giovane con le ali ripiegate"
            }
            line(486,396, 397,189, 330,105, 174,165, 47,309,
                178,278, 132,390, 277,339, 256,451, 349,436, 349,488)
            line(330,105, 275,208, 178,278)
            line(330,105, 324,232, 277,339)
            line(330,105, 374,285, 349,436)
            line(397,189, 480,198, 445,230)
            line(633,212, 653,127, 690,196)
            jewels(330,105, 47,309, 132,390)
            if (stage == 2) return "Drago dalle grandi ali di cristallo"
            line(486,396, 492,201, 535,81, 715,48, 873,129,
                757,122, 797,195, 711,151, 727,202)
            line(535,81, 639,77, 757,122)
            line(535,81, 598,111, 711,151)
            line(349,488, 319,466, 297,499, 234,469, 220,511)
            line(688,489, 780,455, 823,412, 876,420, 836,427,
                850,455, 810,449, 784,495, 726,517, 646,531)
            line(858,308, 922,275, 963,303, 917,340, 858,308)
            line(119,484, 104,420, 194,471, 220,511)
            jewels(715,48, 922,275, 917,340, 104,420, 535,81)
            return "Drago in volo tra schegge di cristallo e doppia ala"
        }


        fun owl(): String {
            // Counterposed eyes, heart-shaped facial disc and breast.
            mirror(500,179, 435,169, 320,106, 352,214, 346,279, 416,350, 500,381)
            mirror(500,244, 447,202, 389,215, 385,262, 427,295, 481,269, 500,244)
            mirror(500,244, 481,296, 500,333)
            mirror(389,215, 431,248, 481,269)
            mirror(416,350, 383,422, 425,499, 500,544)
            mirror(416,350, 438,402, 500,434)
            mirror(425,499, 472,463, 500,487)
            jewels(431,248, 569,248, 500,333, 500,434)
            if (stage == 1) {
                mirror(352,214, 288,299, 251,425, 283,542, 359,463, 383,422)
                mirror(288,299, 306,379, 283,542)
                mirror(425,499, 400,557, 435,580, 464,545)
                line(163,580, 302,564, 435,580, 565,580, 733,552, 847,562)
                return "Giovane gufo appollaiato su un ramo"
            }
            mirror(346,279, 258,239, 157,180, 59,73,
                89,221, 175,321, 84,284, 165,386, 267,427,
                171,429, 281,490, 383,422)
            mirror(89,221, 233,343, 346,279)
            mirror(233,343, 267,427)
            mirror(175,321, 233,343, 281,490)
            jewels(59,73, 941,73, 233,343, 767,343)
            if (stage == 2) {
                mirror(425,499, 354,588, 445,566, 500,620)
                return "Gufo con ali di stelle spiegate"
            }
            mirror(425,499, 308,567, 401,589, 456,555, 438,616, 500,659)
            mirror(500,55, 439,89, 396,81, 402,132, 500,158)
            mirror(500,55, 479,108, 500,158)
            mirror(59,73, 159,103, 217,165, 258,239)
            mirror(281,490, 221,541, 308,567)
            jewels(500,55, 396,81, 604,81, 500,659, 308,567, 692,567)
            return "Gufo coronato con ali e coda di luce"
        }

        fun deer(): String {
            // Milo's antlers bud, fork, then grow into the canopy of an ancient tree.
            line(656,358, 650,308, 590,276, 563,232, 636,247, 665,276,
                711,243, 766,254, 827,245, 816,281, 735,317, 708,423,
                654,487, 456,467, 409,485, 355,421, 333,340, 458,346, 550,361, 656,358)
            line(665,276, 701,283, 735,317)
            line(656,358, 607,398, 654,487)
            line(355,421, 410,381, 456,467)
            line(333,340, 273,326, 311,386, 355,421)
            line(409,485, 335,538, 297,628, 354,620, 368,564, 446,512, 456,467)
            line(607,484, 598,553, 623,628, 660,632, 641,586, 654,487)
            line(456,467, 511,563, 505,597, 550,610, 488,479)
            line(708,423, 772,469, 738,529, 761,547, 805,461, 708,387)
            jewels(701,283, 827,245, 607,398, 410,381)
            if (stage == 1) {
                line(665,276, 622,201, 611,146)
                line(622,201, 571,174)
                line(711,243, 743,182, 792,152)
                line(743,182, 724,134)
                return "Cerbiatto con i primi germogli sui palchi"
            }
            line(665,276, 583,201, 492,200, 411,159, 377,92)
            line(583,201, 550,145, 557,86)
            line(550,145, 483,109)
            line(411,159, 320,153, 241,101)
            line(711,243, 718,149, 675,101, 663,51)
            line(718,149, 786,125, 847,67)
            line(718,149, 773,182, 851,172, 890,123)
            jewels(377,92, 557,86, 847,67, 241,101, 890,123)
            if (stage == 2) return "Cervo con palchi ramificati e zampa sollevata"
            line(377,92, 433,38, 497,44, 557,86, 605,44, 663,51)
            line(241,101, 292,46, 377,92, 320,153, 248,222, 164,243, 123,199,
                183,146, 132,91, 241,101)
            line(320,153, 283,199, 346,233, 458,253, 492,200)
            line(675,101, 744,59, 847,67, 899,58, 952,102, 890,123, 928,179, 851,172)
            line(241,101, 215,177, 248,222)
            line(458,346, 493,393, 550,361, 573,423, 607,398)
            jewels(433,38, 164,243, 952,102, 493,393, 550,361, 573,423)
            return "Cervo antico con una chioma di stelle fra i palchi"
        }

        fun otter(): String {
            // The curve of the spine carries on into the wake behind the tail.
            line(543,189, 541,138, 565,107, 622,86, 678,88, 713,106, 762,103,
                794,126, 766,162, 712,181, 665,185, 685,228, 675,290, 634,363,
                557,417, 443,463, 343,528, 294,582, 329,638, 253,604,
                240,541, 283,457, 404,366, 480,278, 543,189)
            line(543,189, 497,155, 503,119, 541,138)
            line(565,107, 608,145, 655,131, 678,88)
            line(655,131, 712,181)
            line(713,106, 748,139, 794,126)
            line(543,189, 570,224, 546,274, 433,308, 380,345, 460,361, 574,324, 602,265)
            line(685,228, 735,246, 798,212, 837,217, 767,303, 675,290)
            line(404,366, 463,425, 443,463)
            line(557,417, 511,514, 528,562, 588,503, 634,363)
            jewels(655,131, 794,126, 380,345, 837,217, 329,638)
            if (stage == 1) {
                line(192,501, 240,541, 327,524, 417,549)
                return "Lontra che emerge dalla corrente"
            }
            line(240,541, 139,479, 82,384, 120,264, 208,220,
                310,244, 351,315, 274,279, 195,322, 184,412, 283,457)
            line(139,479, 133,381, 195,322)
            line(120,264, 240,248, 274,279)
            line(343,528, 362,580, 445,609, 535,610, 584,598)
            jewels(351,315, 120,264, 445,609)
            if (stage == 2) return "Lontra alla cresta dell’onda"
            line(584,598, 732,546, 797,437, 788,389, 738,362,
                814,337, 896,413, 905,510, 856,586, 727,639, 567,646, 445,609)
            line(896,413, 866,505, 732,546)
            line(814,337, 837,418, 797,437)
            line(543,189, 446,179, 389,120, 276,94, 195,142, 301,136, 378,209, 480,243)
            line(565,107, 490,87, 439,50, 354,57, 389,120)
            line(443,463, 419,523, 463,568, 486,502, 557,417)
            jewels(738,362, 896,413, 856,586, 195,142, 439,50)
            return "Lontra con criniera di cometa fra due onde"
        }
    }
}
